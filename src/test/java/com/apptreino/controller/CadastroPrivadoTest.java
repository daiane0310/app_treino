package com.apptreino.controller;

import com.apptreino.config.SecurityConfig;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.CadastroUsuarioRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.security.JwtAuthenticationFilter;
import com.apptreino.security.JwtService;
import com.apptreino.security.RestAccessDeniedHandler;
import com.apptreino.security.RestAuthenticationEntryPoint;
import com.apptreino.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {UsuarioController.class, AuthController.class}, properties = {
        "app.cors.allowed-origins=http://localhost:5173",
        "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "jwt.expiration-ms=60000"
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class,
        RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class CadastroPrivadoTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired BCryptPasswordEncoder encoder;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean CadastroUsuarioRepository cadastros;
    @MockitoBean UsuarioService usuarioService;

    @Test
    void rejeitaCadastroAnonimo() throws Exception {
        mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content(dados("ADMIN")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(usuarios, cadastros);
    }

    @ParameterizedTest
    @EnumSource(value = TipoUsuario.class, names = {"ALUNO", "PERSONAL"})
    void rejeitaCadastroSemPerfilAdministrativo(TipoUsuario tipo) throws Exception {
        mvc.perform(post("/usuarios").header("Authorization", token(tipo))
                        .contentType(MediaType.APPLICATION_JSON).content(dados("ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(usuarios, cadastros);
    }

    @Test
    void administradorPodeCadastrarAlunoSemExporSenha() throws Exception {
        when(cadastros.inserir(anyString(), anyString(), anyString(), any(TipoUsuario.class)))
                .thenReturn(Optional.of(42L));
        mvc.perform(post("/usuarios").header("Authorization", token(TipoUsuario.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(dados("ALUNO")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ALUNO"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.hash").doesNotExist());
        verify(cadastros).inserir(eq("Conta teste"), eq("conta@example.test"),
                argThat(hash -> encoder.matches("senha-sintetica", hash)), eq(TipoUsuario.ALUNO));
    }

    @Test
    void cadastroInvalidoPreservaSessaoAdministrativa() throws Exception {
        String administracao = token(TipoUsuario.ADMIN);
        mvc.perform(post("/usuarios").header("Authorization", administracao)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").isString())
                .andExpect(jsonPath("$.campos.email").isString())
                .andExpect(jsonPath("$.campos.senha").isString())
                .andExpect(jsonPath("$.campos.tipo").isString());
        verifyNoInteractions(usuarios, cadastros);

        when(cadastros.inserir(anyString(), anyString(), anyString(), any(TipoUsuario.class)))
                .thenReturn(Optional.of(42L));
        mvc.perform(post("/usuarios").header("Authorization", administracao)
                        .contentType(MediaType.APPLICATION_JSON).content(dados("PERSONAL")))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "null", "[]", "{\"tipo\":0}", "{\"senha\":1234}"})
    void rejeitaCorpoInvalidoSemEcoarEntrada(String corpo) throws Exception {
        mvc.perform(post("/usuarios").header("Authorization", token(TipoUsuario.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.corpo").isString());
        verifyNoInteractions(usuarios, cadastros);
    }

    @Test
    void rejeitaEmailPerfilESenhaInvalidos() throws Exception {
        String body = """
                {"nome":"Conta","email":"invalido","senha":"%s","tipo":"SUPERUSER"}
                """.formatted("á".repeat(37));
        mvc.perform(post("/usuarios").header("Authorization", token(TipoUsuario.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").isString())
                .andExpect(jsonPath("$.campos.senha").isString())
                .andExpect(jsonPath("$.campos.tipo").isString())
                .andExpect(result -> assertFalse(result.getResponse().getContentAsString().contains("ááá")));
        verifyNoInteractions(usuarios, cadastros);
    }

    @Test
    void retornaConflitoParaEmailDuplicado() throws Exception {
        when(cadastros.inserir(anyString(), eq("conta@example.test"), anyString(), eq(TipoUsuario.ALUNO)))
                .thenReturn(Optional.empty());
        mvc.perform(post("/usuarios").header("Authorization", token(TipoUsuario.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(dados("ALUNO")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("E-mail já cadastrado"));
        verifyNoInteractions(usuarios);
    }

    @Test
    void loginSemSenhaComContaExistenteRetornaCredenciaisInvalidas() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"conta@example.test\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("E-mail ou senha inválidos"));
        verifyNoInteractions(usuarios, cadastros);
    }

    @Test
    void loginValidoRetornaTokenSemDadosDeSenha() throws Exception {
        when(usuarios.findByEmail("conta@example.test")).thenReturn(Optional.of(
                new Usuario(1L, "Conta", "conta@example.test", encoder.encode("senha-sintetica"), TipoUsuario.ADMIN)));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(dados("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.hash").doesNotExist());
    }

    @Test
    void permitePreflightDoFrontendConfigurado() throws Exception {
        mvc.perform(options("/usuarios")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
        verifyNoInteractions(usuarios, cadastros);
    }

    @Test
    void rejeitaPreflightDeOrigemNaoConfigurada() throws Exception {
        mvc.perform(options("/usuarios")
                        .header(HttpHeaders.ORIGIN, "https://outra-origem.example.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        verifyNoInteractions(usuarios, cadastros);
    }

    private String token(TipoUsuario tipo) {
        return "Bearer " + jwt.gerarToken(new Usuario(1L, "Teste", "teste@example.test", "", tipo));
    }

    private String dados(String tipo) {
        return """
                {"nome":"Conta teste","email":"conta@example.test","senha":"senha-sintetica","tipo":"%s"}
                """.formatted(tipo);
    }
}
