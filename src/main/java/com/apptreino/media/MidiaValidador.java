package com.apptreino.media;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class MidiaValidador {
    static final long LIMITE_VIDEO = 20 * 1024 * 1024;
    static final long LIMITE_IMAGEM = 3 * 1024 * 1024;
    static final int DURACAO_VIDEO_SEGUNDOS = 60;
    private static final int LIMITE_PIXELS = 12_000_000;

    private MidiaValidador() {}

    static String preparar(Path arquivo) throws IOException {
        long tamanho = Files.size(arquivo);
        if (tamanho < 12 || tamanho > LIMITE_VIDEO) throw invalida();
        Imagem imagem = null;
        try (var stream = ImageIO.createImageInputStream(arquivo.toFile())) {
            var leitores = ImageIO.getImageReaders(stream);
            if (leitores.hasNext()) {
                var leitor = leitores.next();
                try {
                    imagem = validarImagem(leitor, stream, tamanho);
                } finally {
                    leitor.dispose();
                }
            }
        }
        if (imagem != null) {
            normalizarImagem(arquivo, imagem);
            return imagem.tipo();
        }
        try (var stream = new RandomAccessFile(arquivo.toFile(), "r")) {
            validarVideo(stream, tamanho);
            return "video/mp4";
        }
    }

    private record Imagem(String tipo, BufferedImage pixels) {}

    private static Imagem validarImagem(ImageReader leitor, Object stream, long tamanho) throws IOException {
        String tipo = switch (leitor.getFormatName()) {
            case "JPEG" -> "image/jpeg";
            case "png" -> "image/png";
            default -> throw invalida();
        };
        if (tamanho > LIMITE_IMAGEM) throw new IllegalArgumentException("Imagens podem ter até 3 MiB");
        leitor.setInput(stream, true, true);
        try {
            if ((long) leitor.getWidth(0) * leitor.getHeight(0) > LIMITE_PIXELS) throw invalida();
            return new Imagem(tipo, leitor.read(0));
        } catch (IOException exception) {
            throw invalida();
        }
    }

    private static void normalizarImagem(Path arquivo, Imagem imagem) throws IOException {
        // Persiste apenas pixels decodificados para remover metadados como EXIF e GPS.
        Path normalizada = Files.createTempFile("kady-midia-imagem-", ".bin");
        try {
            String formato = imagem.tipo.equals("image/png") ? "png" : "jpeg";
            if (!ImageIO.write(imagem.pixels, formato, normalizada.toFile())) throw invalida();
            if (Files.size(normalizada) > LIMITE_IMAGEM) {
                throw new IllegalArgumentException("Imagem processada ultrapassa 3 MiB; reduza a resolução");
            }
            Files.move(normalizada, arquivo, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(normalizada);
        }
    }

    private static void validarVideo(RandomAccessFile stream, long tamanho) throws IOException {
        Caixa formato = caixa(stream, 0, tamanho);
        if (!formato.eh("ftyp") || formato.fim - formato.conteudo < 8) throw invalida();

        Caixa metadados = localizar(stream, formato.fim, tamanho, "moov");
        Caixa dados = localizar(stream, formato.fim, tamanho, "mdat");
        if (metadados == null || dados == null || dados.conteudo >= dados.fim
                || localizar(stream, formato.fim, tamanho, "moof") != null) throw invalida();
        validarDuracao(stream, localizar(stream, metadados.conteudo, metadados.fim, "mvhd"), true);
        boolean temVideo = false;
        for (long pos = metadados.conteudo; pos < metadados.fim;) {
            Caixa trilha = caixa(stream, pos, metadados.fim);
            pos = trilha.fim;
            if (!trilha.eh("trak")) continue;
            Caixa midia = localizar(stream, trilha.conteudo, trilha.fim, "mdia");
            if (midia == null) throw invalida();
            validarDuracao(stream, localizar(stream, midia.conteudo, midia.fim, "mdhd"), false);
            Caixa tipoMidia = localizar(stream, midia.conteudo, midia.fim, "hdlr");
            if (tipoMidia == null || tipoMidia.fim - tipoMidia.conteudo < 12) throw invalida();
            stream.seek(tipoMidia.conteudo + 8);
            temVideo |= stream.readInt() == 0x76696465; // "vide"
            if (localizar(stream, midia.conteudo, midia.fim, "minf") == null) throw invalida();
        }
        if (!temVideo) throw invalida();
    }

    private static void validarDuracao(RandomAccessFile stream, Caixa cabecalho, boolean positiva) throws IOException {
        if (cabecalho == null || cabecalho.fim - cabecalho.conteudo < 20) throw invalida();
        stream.seek(cabecalho.conteudo);
        int versao = stream.readUnsignedByte();
        int offset = switch (versao) {
            case 0 -> 12;
            case 1 -> 20;
            default -> throw invalida();
        };
        if (cabecalho.fim - cabecalho.conteudo < (versao == 0 ? 20 : 32)) throw invalida();
        stream.seek(cabecalho.conteudo + offset);
        long escala = Integer.toUnsignedLong(stream.readInt());
        long duracao = versao == 0 ? Integer.toUnsignedLong(stream.readInt()) : stream.readLong();
        if (escala == 0 || duracao < 0 || (positiva && duracao == 0) || duracao > escala * DURACAO_VIDEO_SEGUNDOS) {
            throw new IllegalArgumentException("Vídeos devem ter até 60 segundos");
        }
    }

    private static Caixa localizar(RandomAccessFile stream, long pos, long limite, String tipo) throws IOException {
        while (pos < limite) {
            Caixa atual = caixa(stream, pos, limite);
            if (atual.eh(tipo)) return atual;
            pos = atual.fim;
        }
        return null;
    }

    private static Caixa caixa(RandomAccessFile stream, long pos, long limite) throws IOException {
        if (limite - pos < 8) throw invalida();
        stream.seek(pos);
        long tamanho = Integer.toUnsignedLong(stream.readInt());
        int tipo = stream.readInt();
        long cabecalho = 8;
        if (tamanho == 1) {
            cabecalho = 16;
            if (limite - pos < cabecalho) throw invalida();
            tamanho = stream.readLong();
        } else if (tamanho == 0) {
            tamanho = limite - pos;
        }
        if (tamanho < cabecalho || tamanho > limite - pos) throw invalida();
        return new Caixa(tipo, pos + cabecalho, pos + tamanho);
    }

    private record Caixa(int tipo, long conteudo, long fim) {
        boolean eh(String nome) {
            int esperado = 0;
            for (int i = 0; i < 4; i++) esperado = (esperado << 8) | nome.charAt(i);
            return tipo == esperado;
        }
    }

    private static IllegalArgumentException invalida() {
        return new IllegalArgumentException("Envie uma imagem JPEG/PNG válida ou um vídeo MP4 válido");
    }
}
