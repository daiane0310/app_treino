package com.apptreino.media;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class MidiaStorageSupabase implements MidiaStorage {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final String base;
    private final String chave;

    MidiaStorageSupabase(URI origem, String bucket, String chave) {
        if (!"https".equals(origem.getScheme()) || origem.getHost() == null
                || !origem.getHost().matches("[a-z0-9]+\\.supabase\\.co")
                || !origem.getPath().matches("/?") || origem.getUserInfo() != null
                || origem.getRawQuery() != null || origem.getFragment() != null
                || origem.getPort() != -1 || !bucket.matches("[a-zA-Z0-9_-]+") || chave.isBlank()) {
            throw new IllegalArgumentException("Armazenamento Supabase sem configuração válida");
        }
        this.base = "https://" + origem.getHost() + "/storage/v1/object/" + bucket;
        this.chave = chave;
    }

    private HttpRequest.Builder requisicao(URI uri) {
        var pedido = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(45)).header("apikey", chave);
        // Chaves legadas são JWT. As novas chaves secretas usam apenas apikey.
        if (!chave.startsWith("sb_secret_")) pedido.header("Authorization", "Bearer " + chave);
        return pedido;
    }

    private <T> HttpResponse<T> enviar(HttpRequest request, HttpResponse.BodyHandler<T> handler) throws IOException {
        try {
            return http.send(request, handler);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Operação de storage interrompida", exception);
        }
    }

    @Override
    public void gravar(UUID id, String tipo, Path arquivo) throws IOException {
        var request = requisicao(URI.create(base + "/" + id)).header("Content-Type", tipo)
                .header("Cache-Control", "no-store").POST(HttpRequest.BodyPublishers.ofFile(arquivo)).build();
        sucesso(enviar(request, HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    @Override
    public InputStream abrir(UUID id) throws IOException {
        var request = requisicao(URI.create(base + "/" + id)).GET().build();
        var resposta = enviar(request, HttpResponse.BodyHandlers.ofInputStream());
        if (resposta.statusCode() != 200) {
            resposta.body().close();
            throw new IOException("Armazenamento privado indisponível");
        }
        return resposta.body();
    }

    @Override
    public void excluir(UUID id) throws IOException {
        var body = json.writeValueAsString(Map.of("prefixes", List.of(id.toString())));
        var request = requisicao(URI.create(base)).header("Content-Type", "application/json")
                .method("DELETE", HttpRequest.BodyPublishers.ofString(body)).build();
        int status = enviar(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        if (status != 404) sucesso(status);
    }

    private void sucesso(int status) throws IOException {
        if (status < 200 || status >= 300) throw new IOException("Armazenamento privado indisponível");
    }
}
