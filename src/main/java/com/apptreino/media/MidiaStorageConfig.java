package com.apptreino.media;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Configuration
@EnableScheduling
public class MidiaStorageConfig {
    @Bean
    MidiaStorage midiaStorage(
            @Value("${app.media.storage:disabled}") String modo,
            @Value("${app.media.local-directory:}") String diretorio,
            @Value("${app.media.supabase-url:}") String url,
            @Value("${app.media.supabase-bucket:}") String bucket,
            @Value("${app.media.supabase-key:}") String chave
    ) throws IOException {
        return switch (modo) {
            case "disabled" -> new MidiaStorage() {
                public void gravar(UUID id, String tipo, Path arquivo) throws IOException { throw indisponivel(); }
                public InputStream abrir(UUID id) throws IOException { throw indisponivel(); }
                public void excluir(UUID id) throws IOException { throw indisponivel(); }

                private IOException indisponivel() {
                    return new IOException("Armazenamento privado desabilitado");
                }
            };
            case "local" -> {
                if (diretorio.isBlank()) throw new IllegalArgumentException("Diretório privado não configurado");
                yield new Local(Path.of(diretorio));
            }
            case "supabase" -> new MidiaStorageSupabase(URI.create(url), bucket, chave);
            default -> throw new IllegalArgumentException("Modo de armazenamento de mídias desconhecido");
        };
    }

    static final class Local implements MidiaStorage {
        private final Path raiz;

        Local(Path raiz) throws IOException {
            this.raiz = Files.createDirectories(raiz).toRealPath();
        }

        @Override
        public void gravar(UUID chave, String tipo, Path arquivo) throws IOException {
            Files.copy(arquivo, raiz.resolve(chave.toString()));
        }

        @Override
        public InputStream abrir(UUID chave) throws IOException {
            return Files.newInputStream(raiz.resolve(chave.toString()));
        }

        @Override
        public void excluir(UUID chave) throws IOException {
            Files.deleteIfExists(raiz.resolve(chave.toString()));
        }
    }
}
