package com.apptreino.controller;

import com.apptreino.config.SecurityConfig;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.security.JwtAuthenticationFilter;
import com.apptreino.security.JwtService;
import com.apptreino.security.RestAccessDeniedHandler;
import com.apptreino.security.RestAuthenticationEntryPoint;
import com.apptreino.service.ContaService;
import com.apptreino.service.UsuarioService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {UsuarioController.class, ContaController.class, AuthController.class}, properties = {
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
    @MockitoBean ContaService contas;
    @MockitoBean UsuarioService usuarioService;

    @Test
    void rejeitaCadastroAnonimo() throws Exception {
        mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(usuarios, contas);
    }

    @ParameterizedTest
    @EnumSource(value = TipoUsuario.class, names = {"ALUNO", "PERSONAL"})
    void rejeitaCadastroEGestaoSemPerfilAdministrativo(TipoUsuario tipo) throws Exception {
        String token = token(tipo);
        mvc.perform(post("/usuarios").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/usuarios/1/conta").header("Authorization", token))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/usuarios/1/desativar").header("Authorization", token))
                .andExpect(status().isForbidden());
        verifyNoInteractions(contas);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "null", "[]", "{\"tipo\":0}", "{\"cpf\":1234}", "{\"senha\":1234}"})
    void rejeitaCorpoInvalidoSemChamarServico(String corpo) throws Exception {
        mvc.perform(post("/usuarios").header("Authorization", token(TipoUsuario.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").isString());
        verifyNoInteractions(contas);
    }

    @Test
    void loginSemSenhaComContaExistenteRetornaCredenciaisInvalidas() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"conta@example.test\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("E-mail ou senha inválidos"));
        verifyNoInteractions(usuarios, contas);
    }

    @Test
    void loginValidoRetornaTokenSemDadosDeSenha() throws Exception {
        when(usuarios.findByEmail("conta@example.test")).thenReturn(Optional.of(
                new Usuario(1L, "Conta", "conta@example.test", encoder.encode("senha-sintetica"), TipoUsuario.ADMIN)));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"conta@example.test\",\"senha\":\"senha-sintetica\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.hash").doesNotExist());
    }

    @Test
    void sessaoSemVersaoContinuaValidaAposTrocaDoEmail() throws Exception {
        var usuario = new Usuario(1L, "Conta", "novo@example.test", "", TipoUsuario.ALUNO);
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(usuarioService.buscarUsuarioAutenticado(any())).thenAnswer(invocation -> {
            org.springframework.security.core.Authentication authAtual = invocation.getArgument(0);
            return new com.apptreino.dto.UsuarioMeResponse(1L, "Conta", authAtual.getName(), TipoUsuario.ALUNO);
        });
        var chave = io.jsonwebtoken.security.Keys.hmacShaKeyFor(new byte[32]);
        String tokenLegado = io.jsonwebtoken.Jwts.builder()
                .subject("antigo@example.test").claim("id", 1)
                .claim("email", "antigo@example.test").claim("tipo", "ALUNO")
                .expiration(java.util.Date.from(java.time.Instant.now().plusSeconds(60)))
                .signWith(chave, io.jsonwebtoken.Jwts.SIG.HS256).compact();
        mvc.perform(get("/usuarios/me").header("Authorization", "Bearer " + tokenLegado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("novo@example.test"));
    }

    @Test
    void permitePreflightDoFrontendConfigurado() throws Exception {
        mvc.perform(options("/usuarios")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
        verifyNoInteractions(usuarios, contas);
    }

    @Test
    void rejeitaPreflightDeOrigemNaoConfigurada() throws Exception {
        mvc.perform(options("/usuarios")
                        .header(HttpHeaders.ORIGIN, "https://outra-origem.example.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        verifyNoInteractions(usuarios, contas);
    }

    private String token(TipoUsuario tipo) {
        var usuario = new Usuario(1L, "Teste", "teste@example.test", "", tipo);
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        return "Bearer " + jwt.gerarToken(usuario);
    }
}
