package com.apptreino.service;

import com.apptreino.dto.CadastroUsuarioRequest;
import com.apptreino.model.StatusConta;
import com.apptreino.model.TipoUsuario;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaService {
    private static final Pattern EMAIL = Pattern.compile(
            "[a-z0-9!#$%&'*+/=?^_\\x60{|}~-]+(?:\\.[a-z0-9!#$%&'*+/=?^_\\x60{|}~-]+)*"
            + "@(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?");
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
    // Serializa o cadastro, alterações de e-mail/CPF e as decisões sobre o último ADMIN.
    private static final long LOCK_CADASTRO = 269386410891L;

    public record Dados(String nome, String email, String cpf, String nascimento) {
        @Override public String toString() { return "Dados cadastrais"; }
    }

    public record Conta(long id, String nome, String email, TipoUsuario tipo,
                        String cpf, LocalDate nascimento, StatusConta status) {
        @Override public String toString() { return "Conta " + id; }
    }

    public record Auditoria(String acao, long administradorId, java.time.OffsetDateTime ocorridoEm) {}
    private record Registro(Conta conta, boolean senhaDefinida) {}

    public static class Validacao extends RuntimeException {
        private final Map<String, String> campos;
        public Validacao(Map<String, String> campos) {
            super("Dados de cadastro inválidos");
            this.campos = Map.copyOf(campos);
        }
        public Map<String, String> getCampos() { return campos; }
    }

    public static class Conflito extends RuntimeException {
        public Conflito(String mensagem) { super(mensagem); }
    }

    public static class EmailIndisponivel extends RuntimeException {
        public EmailIndisponivel() { super("O envio de e-mail ainda não está disponível."); }
    }

    private enum Finalidade {
        CONVITE("24 hours", "Seu convite para o Kady", "/primeiro-acesso"),
        RECUPERACAO("30 minutes", "Redefina sua senha do Kady", "/redefinir-senha");

        private final String duracao;
        private final String assunto;
        private final String caminho;
        Finalidade(String duracao, String assunto, String caminho) {
            this.duracao = duracao;
            this.assunto = assunto;
            this.caminho = caminho;
        }
    }

    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder encoder;
    private final ApplicationEventPublisher eventos;
    private final ContaEmail email;
    private final SecretKeySpec chaveLimites;
    private final SecureRandom aleatorio = new SecureRandom();

    public ContaService(JdbcTemplate jdbc, BCryptPasswordEncoder encoder,
                        ApplicationEventPublisher eventos, ContaEmail email,
                        @Value("${jwt.secret}") String segredo) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.eventos = eventos;
        this.email = email;
        this.chaveLimites = new SecretKeySpec(Base64.getDecoder().decode(segredo), "HmacSHA256");
    }

    public static String normalizarEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public Conta cadastrar(CadastroUsuarioRequest request, String administrador) {
        var campos = new LinkedHashMap<String, String>();
        var dados = validarDados(new Dados(request.nome(), request.email(), request.cpf(), request.nascimento()),
                true, campos);
        var tipo = validarTipo(request.tipo(), campos);
        if (request.senha() != null) campos.put("senha", "A senha é definida pelo usuário após o convite.");
        if (!campos.isEmpty()) throw new Validacao(campos);
        bloquearAdministracao();
        long administradorId = exigirAdministrador(administrador);
        verificarDuplicidade(0L, dados.cpf(), dados.email());
        exigirEmailConfigurado();
        Long id = jdbc.queryForObject("""
                INSERT INTO usuarios (nome, email, senha, tipo, cpf, nascimento, status, senha_definida)
                VALUES (?, ?, ?, ?, ?, ?, 'AGUARDANDO_ATIVACAO', false)
                RETURNING id
                """, Long.class, dados.nome(), dados.email(), encoder.encode(novoToken()), tipo.name(),
                dados.cpf(), LocalDate.parse(dados.nascimento()));
        auditoria(administradorId, id, "CADASTRO");
        emitir(id, dados.email(), Finalidade.CONVITE);
        return consultar(id);
    }

    public Conta consultar(long id) {
        return buscarRegistro(id, false).conta();
    }

    public List<Auditoria> auditoria(long id) {
        consultar(id);
        return jdbc.query("""
                SELECT acao, administrador_id, ocorrido_em
                FROM contas_auditoria WHERE usuario_id = ?
                ORDER BY id DESC LIMIT 50
                """, (row, index) -> new Auditoria(row.getString("acao"), row.getLong("administrador_id"),
                row.getObject("ocorrido_em", java.time.OffsetDateTime.class)), id);
    }

    @Transactional
    public Conta editar(long id, Dados dadosEnviados, String administrador) {
        var campos = new LinkedHashMap<String, String>();
        var dados = validarDados(dadosEnviados, false, campos);
        if (!campos.isEmpty()) throw new Validacao(campos);
        bloquearAdministracao();
        long administradorId = exigirAdministrador(administrador);
        var atual = buscarRegistro(id, true).conta();
        if (dados.cpf() == null && atual.cpf() != null) {
            campos.put("cpf", "O CPF já foi preenchido e precisa ser informado.");
        }
        if (dados.nascimento() == null && atual.nascimento() != null) {
            campos.put("nascimento", "A data de nascimento já foi preenchida e precisa ser informada.");
        }
        if (!campos.isEmpty()) throw new Validacao(campos);
        boolean emailMudou = !normalizarEmail(atual.email()).equals(dados.email());
        verificarDuplicidade(id, dados.cpf(), emailMudou ? dados.email() : null);
        jdbc.update("""
                UPDATE usuarios SET nome = ?, email = ?, cpf = ?, nascimento = ? WHERE id = ?
                """, dados.nome(), emailMudou ? dados.email() : atual.email(),
                dados.cpf(), dados.nascimento() == null ? null : LocalDate.parse(dados.nascimento()), id);
        if (emailMudou) invalidarLinks(id);
        auditoria(administradorId, id, emailMudou ? "EDICAO_COM_EMAIL" : "EDICAO");
        return consultar(id);
    }

    @Transactional
    public Conta alterarStatus(long id, boolean ativar, String administrador) {
        bloquearAdministracao();
        long administradorId = exigirAdministrador(administrador);
        var registro = buscarRegistro(id, true);
        var atual = registro.conta();
        if (ativar) {
            if (atual.status() != StatusConta.DESATIVADA) return atual;
            String destino = registro.senhaDefinida() ? "ATIVA" : "AGUARDANDO_ATIVACAO";
            jdbc.update("UPDATE usuarios SET status = ? WHERE id = ?", destino, id);
            auditoria(administradorId, id, "REATIVACAO");
        } else {
            if (atual.status() == StatusConta.DESATIVADA) return atual;
            if (atual.tipo() == TipoUsuario.ADMIN && atual.status() == StatusConta.ATIVA
                    && jdbc.queryForObject("SELECT count(*) FROM usuarios WHERE tipo = 'ADMIN' AND status = 'ATIVA'",
                    Long.class) <= 1L) {
                throw new Conflito("Mantenha pelo menos um administrador ativo.");
            }
            jdbc.update("""
                    UPDATE usuarios SET status = 'DESATIVADA', versao_sessao = versao_sessao + 1 WHERE id = ?
                    """, id);
            invalidarLinks(id);
            auditoria(administradorId, id, "DESATIVACAO");
        }
        return consultar(id);
    }

    @Transactional
    public void redefinir(long id, String senha, String confirmacao, String administrador) {
        validarSenha(senha, confirmacao);
        bloquearAdministracao();
        long administradorId = exigirAdministrador(administrador);
        var conta = buscarRegistro(id, true).conta();
        if (conta.status() != StatusConta.ATIVA) {
            throw new Conflito("A redefinição administrativa está disponível para contas ativas.");
        }
        aplicarSenha(id, senha);
        auditoria(administradorId, id, "REDEFINICAO_ADMINISTRATIVA");
    }

    @Transactional
    public boolean reenviar(long id, String administrador) {
        bloquearAdministracao();
        long administradorId = exigirAdministrador(administrador);
        var conta = buscarRegistro(id, true).conta();
        if (conta.status() != StatusConta.AGUARDANDO_ATIVACAO) {
            throw new Conflito("O convite é aplicável apenas a contas aguardando ativação.");
        }
        exigirEmailConfigurado();
        if (!permitido("convite-conta:" + id, 3) || !permitido("convite-admin:" + administradorId, 30)) {
            return false;
        }
        emitir(id, conta.email(), Finalidade.CONVITE);
        auditoria(administradorId, id, "REENVIO_CONVITE");
        return true;
    }

    @Transactional
    public void recuperar(String emailSolicitado) {
        String endereco = normalizarEmail(emailSolicitado);
        if (!email.configurado() || !emailValido(endereco) || !permitido("recuperacao-global", 300)
                || !permitido("recuperacao:" + endereco, 3)) {
            return;
        }
        var encontrados = jdbc.queryForList("""
                SELECT id FROM usuarios WHERE lower(btrim(email)) = ? LIMIT 2
                """, Long.class, endereco);
        if (encontrados.size() != 1) return;
        long id = encontrados.getFirst();
        var conta = buscarRegistro(id, true).conta();
        if (conta.status() == StatusConta.ATIVA && normalizarEmail(conta.email()).equals(endereco)) {
            // Pedidos públicos repetidos não revogam o link já enviado.
            var vigente = jdbc.queryForObject("""
                    SELECT EXISTS (SELECT 1 FROM contas_links WHERE usuario_id = ?
                       AND finalidade = 'RECUPERACAO' AND expira_em > CURRENT_TIMESTAMP)
                    """, Boolean.class, id);
            if (!Boolean.TRUE.equals(vigente)) emitir(id, conta.email(), Finalidade.RECUPERACAO);
        }
    }

    @Transactional
    public boolean consumir(String token, String senha, String confirmacao, boolean convite) {
        validarSenha(senha, confirmacao);
        if (!permitido("consumo-global", 600) || token == null || !TOKEN.matcher(token).matches()) return false;
        String hash = hash(token);
        if (!permitido("consumo:" + hash, 10)) return false;
        var finalidade = convite ? Finalidade.CONVITE : Finalidade.RECUPERACAO;
        var encontrados = jdbc.queryForList("""
                SELECT usuario_id FROM contas_links WHERE hash = ? AND finalidade = ?
                """, Long.class, hash, finalidade.name());
        if (encontrados.isEmpty()) return false;
        long id = encontrados.getFirst();
        var conta = buscarRegistro(id, true).conta();
        if (conta.status() != (convite ? StatusConta.AGUARDANDO_ATIVACAO : StatusConta.ATIVA)) return false;
        var valido = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM contas_links WHERE hash = ? AND finalidade = ?
                    AND expira_em > CURRENT_TIMESTAMP)
                """, Boolean.class, hash, finalidade.name());
        if (!Boolean.TRUE.equals(valido)) return false;
        aplicarSenha(id, senha);
        return true;
    }

    private long exigirAdministrador(String email) {
        return jdbc.queryForList("""
                SELECT id FROM usuarios WHERE email = ? AND tipo = 'ADMIN' AND status = 'ATIVA'
                """, Long.class, email).stream().findFirst().orElseThrow(() -> new AccessDeniedException("Conta indisponível"));
    }

    private void bloquearAdministracao() {
        jdbc.query("SELECT pg_advisory_xact_lock(?)", rs -> {}, LOCK_CADASTRO);
    }

    private Registro buscarRegistro(long id, boolean bloquear) {
        return jdbc.query("""
                SELECT id, nome, email, tipo, cpf, nascimento, status, senha_definida
                FROM usuarios WHERE id = ?
                """ + (bloquear ? " FOR UPDATE" : ""), (row, index) -> new Registro(
                new Conta(row.getLong("id"), row.getString("nome"), row.getString("email"),
                        TipoUsuario.valueOf(row.getString("tipo")), row.getString("cpf"),
                        row.getObject("nascimento", LocalDate.class), StatusConta.valueOf(row.getString("status"))),
                row.getBoolean("senha_definida")), id).stream().findFirst()
                .orElseThrow(() -> new NoSuchElementException("Usuário não encontrado"));
    }

    private void verificarDuplicidade(long id, String cpf, String endereco) {
        if (endereco != null && Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM usuarios WHERE lower(btrim(email)) = ? AND id <> ?)
                """, Boolean.class, endereco, id))) {
            throw new Conflito("E-mail já cadastrado");
        }
        if (cpf != null && Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM usuarios WHERE cpf = ? AND id <> ?)
                """, Boolean.class, cpf, id))) {
            throw new Conflito("CPF já cadastrado");
        }
    }

    private void auditoria(long admin, long alvo, String acao) {
        jdbc.update("INSERT INTO contas_auditoria (administrador_id, usuario_id, acao) VALUES (?, ?, ?)",
                admin, alvo, acao);
    }

    private void aplicarSenha(long id, String senha) {
        jdbc.update("""
                UPDATE usuarios SET senha = ?, senha_definida = true, status = 'ATIVA',
                versao_sessao = versao_sessao + 1 WHERE id = ?
                """, encoder.encode(senha), id);
        invalidarLinks(id);
    }

    private void invalidarLinks(long id) {
        jdbc.update("DELETE FROM contas_links WHERE usuario_id = ?", id);
    }

    private void exigirEmailConfigurado() {
        if (!email.configurado()) throw new EmailIndisponivel();
    }

    private void emitir(long id, String destino, Finalidade finalidade) {
        String token = novoToken();
        jdbc.update("""
                INSERT INTO contas_links (hash, usuario_id, finalidade, expira_em)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP + CAST(? AS interval))
                ON CONFLICT (usuario_id, finalidade) DO UPDATE
                SET hash = EXCLUDED.hash, expira_em = EXCLUDED.expira_em
                """, hash(token), id, finalidade.name(), finalidade.duracao);
        eventos.publishEvent(new ContaEmail.Mensagem(destino, finalidade.assunto, finalidade.caminho, token));
    }

    private boolean permitido(String chave, int maximo) {
        long janela = System.currentTimeMillis() / 900_000;
        jdbc.update("DELETE FROM contas_limites WHERE janela < ?", janela - 1);
        return !jdbc.query("""
                INSERT INTO contas_limites (chave, janela, tentativas) VALUES (?, ?, 1)
                ON CONFLICT (chave, janela) DO UPDATE SET tentativas = contas_limites.tentativas + 1
                  WHERE contas_limites.tentativas < ? RETURNING 1
                """, (row, index) -> 1, hashLimite(chave), janela, maximo).isEmpty();
    }

    private static TipoUsuario validarTipo(String valor, Map<String, String> campos) {
        try {
            return TipoUsuario.valueOf(valor == null ? "" : valor);
        } catch (IllegalArgumentException exception) {
            campos.put("tipo", "Selecione um perfil válido.");
            return null;
        }
    }

    private static boolean emailValido(String endereco) {
        return endereco.length() <= 255 && endereco.indexOf(0) < 0 && EMAIL.matcher(endereco).matches();
    }

    private static Dados validarDados(Dados dados, boolean obrigatorios, Map<String, String> campos) {
        String nome = dados.nome() == null ? "" : dados.nome().strip();
        if (nome.isBlank() || nome.length() > 255 || nome.indexOf(0) >= 0) {
            campos.put("nome", "Informe um nome de até 255 caracteres.");
        }
        String endereco = normalizarEmail(dados.email());
        if (!emailValido(endereco)) campos.put("email", "Informe um e-mail válido de até 255 caracteres.");

        String cpf = dados.cpf() == null ? "" : dados.cpf().strip();
        String digitos = cpf.replace(".", "").replace("-", "");
        if ((obrigatorios || !cpf.isBlank())
                && (!cpf.matches("[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}") || !cpfValido(digitos))) {
            campos.put("cpf", "Informe um CPF válido.");
        }
        String nascimento = dados.nascimento();
        if (nascimento != null && nascimento.isBlank()) nascimento = null;
        if (obrigatorios || nascimento != null) {
            try {
                if (nascimento == null || !nascimento.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                    throw new java.time.DateTimeException("Formato de data inválido");
                }
                var data = LocalDate.parse(nascimento);
                if (data.getYear() == 0 || data.isAfter(LocalDate.now(ZoneOffset.UTC))) {
                    throw new java.time.DateTimeException("Nascimento inválido");
                }
            } catch (java.time.DateTimeException exception) {
                campos.put("nascimento", "Informe uma data de nascimento válida.");
            }
        }
        return new Dados(nome, endereco, digitos.isEmpty() ? null : digitos, nascimento);
    }

    static boolean cpfValido(String valor) {
        if (!valor.matches("[0-9]{11}") || valor.chars().distinct().count() == 1) return false;
        for (int tamanho = 9; tamanho <= 10; tamanho++) {
            int soma = 0;
            for (int i = 0; i < tamanho; i++) soma += (valor.charAt(i) - '0') * (tamanho + 1 - i);
            if ((soma * 10) % 11 % 10 != valor.charAt(tamanho) - '0') return false;
        }
        return true;
    }

    private static void validarSenha(String senha, String confirmacao) {
        if (senha == null || senha.isBlank() || senha.codePointCount(0, senha.length()) < 12
                || senha.getBytes(StandardCharsets.UTF_8).length > 72 || senha.indexOf(0) >= 0) {
            throw new Validacao(Map.of("senha", "Use pelo menos 12 caracteres e no máximo 72 bytes."));
        }
        if (!senha.equals(confirmacao)) throw new Validacao(Map.of("confirmacao", "As senhas precisam coincidir."));
    }

    private String novoToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashLimite(String valor) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(chaveLimites);
            return HexFormat.of().formatHex(mac.doFinal(("limite-contas:" + valor).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC indisponível", exception);
        }
    }

    private static String hash(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponível", exception);
        }
    }
}
