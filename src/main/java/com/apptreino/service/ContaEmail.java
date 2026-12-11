package com.apptreino.service;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClient;

@Component
public class ContaEmail {
    public record Mensagem(String endereco, String assunto, String caminho, String token) {
        @Override
        public String toString() {
            return "Mensagem de conta";
        }
    }

    @Configuration
    static class ExecutorConfig {
        @Bean
        ThreadPoolTaskExecutor contaEmailExecutor() {
            var executor = new ThreadPoolTaskExecutor();
            executor.setCorePoolSize(1);
            executor.setMaxPoolSize(2);
            executor.setQueueCapacity(50);
            executor.setThreadNamePrefix("conta-email-");
            return executor;
        }
    }

    private final String provedor;
    private final String origem;
    private final String remetente;
    private final String apiKey;
    private final URI destino;
    private final RestClient client;
    private final Executor contaEmailExecutor;

    public ContaEmail(@Value("${app.contas.email.provedor:desativado}") String provedor,
                      @Value("${app.contas.email.origem:}") String origem,
                      @Value("${app.contas.email.remetente:}") String remetente,
                      @Value("${app.contas.email.chave:}") String apiKey,
                      @Value("${app.contas.email.simulador:}") String simulador,
                      @Qualifier("contaEmailExecutor") ThreadPoolTaskExecutor contaEmailExecutor) {
        var factory = new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.contaEmailExecutor = contaEmailExecutor;
        this.provedor = provedor;
        this.origem = origem;
        this.remetente = remetente;
        this.apiKey = apiKey;
        this.destino = switch (provedor) {
            case "desativado" -> null;
            case "resend" -> {
                var url = URI.create(origem);
                if (!"https".equals(url.getScheme()) || url.getHost() == null || url.getUserInfo() != null
                        || url.getRawQuery() != null || url.getRawFragment() != null
                        || !Set.of("", "/").contains(url.getPath()) || origem.endsWith("/")
                        || remetente.isBlank() || apiKey.isBlank()) {
                    throw new IllegalArgumentException("Origem HTTPS, remetente e chave são obrigatórios para o e-mail");
                }
                yield URI.create("https://api.resend.com/emails");
            }
            case "simulado" -> {
                var url = URI.create(simulador);
                if (!"http".equals(url.getScheme()) || !"127.0.0.1".equals(url.getHost()) || url.getUserInfo() != null) {
                    throw new IllegalArgumentException("Simulador de e-mail deve usar loopback");
                }
                if (!origem.startsWith("http://127.0.0.1:")) {
                    throw new IllegalArgumentException("Origem do simulador de e-mail deve usar loopback");
                }
                yield url;
            }
            default -> throw new IllegalArgumentException("Provedor de e-mail inválido");
        };
    }

    public boolean configurado() {
        return destino != null;
    }

    @TransactionalEventListener
    public void programar(Mensagem mensagem) {
        if (!configurado()) return;
        try {
            contaEmailExecutor.execute(() -> enviar(mensagem));
        } catch (RuntimeException exception) {
            LoggerFactory.getLogger(ContaEmail.class).warn("Fila de e-mails de conta indisponível");
        }
    }

    private void enviar(Mensagem mensagem) {
        String link = origem + mensagem.caminho() + "#token=" + mensagem.token();
        try {
            var requisicao = client.post().uri(destino).contentType(MediaType.APPLICATION_JSON);
            if ("resend".equals(provedor)) {
                requisicao.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
            }
            requisicao.body(Map.of(
                    "from", remetente,
                    "to", List.of(mensagem.endereco()),
                    "subject", mensagem.assunto(),
                    "text", "Abra o link para continuar e ignore esta mensagem se não solicitou o acesso.\n\n" + link
            )).retrieve().toBodilessEntity();
        } catch (RuntimeException exception) {
            // A resposta do provedor e o payload podem conter dados pessoais e o link.
            LoggerFactory.getLogger(ContaEmail.class).warn("Falha na entrega de e-mail de conta");
        }
    }
}
