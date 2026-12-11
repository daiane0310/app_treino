package com.apptreino.media;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MidiaValidadorTest {
    @TempDir
    Path temporario;

    @Test
    void normalizaImagemComBaseNoConteudo() throws Exception {
        Path arquivo = temporario.resolve("imagem.html");
        var imagem = new BufferedImage(8, 12, BufferedImage.TYPE_INT_RGB);
        var arquivoLocal = arquivo.toFile();
        ImageIO.write(imagem, "png", arquivoLocal);
        Files.writeString(arquivo, "comentário não pertencente ao PNG", java.nio.file.StandardOpenOption.APPEND);

        assertEquals("image/png", MidiaValidador.preparar(arquivo));
        byte[] normalizada = Files.readAllBytes(arquivo);
        var esperado = temporario.resolve("esperada.png");
        ImageIO.write(imagem, "png", esperado.toFile());
        assertArrayEquals(Files.readAllBytes(esperado), normalizada);
    }

    @Test
    void recusaHtmlDisfarcadoDeImagem() throws Exception {
        Path arquivo = temporario.resolve("imagem.png");
        Files.writeString(arquivo, "<html><script>alert('não é imagem')</script></html>");
        assertThrows(IllegalArgumentException.class, () -> MidiaValidador.preparar(arquivo));
    }

    @Test
    void armazenamentoIsoladoCriaAbreERemove() throws Exception {
        var storage = new MidiaStorageConfig.Local(temporario.resolve("objetos"));
        var chave = UUID.randomUUID();
        var arquivo = Files.writeString(temporario.resolve("entrada"), "conteúdo de teste");

        storage.gravar(chave, "image/png", arquivo);
        try (InputStream stream = storage.abrir(chave)) {
            assertArrayEquals(Files.readAllBytes(arquivo), stream.readAllBytes());
        }
        storage.excluir(chave);
        assertThrows(java.nio.file.NoSuchFileException.class, () -> storage.abrir(chave));
    }
}
