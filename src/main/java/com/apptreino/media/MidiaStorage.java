package com.apptreino.media;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.UUID;

public interface MidiaStorage {
    void gravar(UUID chave, String tipo, Path arquivo) throws IOException;
    InputStream abrir(UUID chave) throws IOException;
    void excluir(UUID chave) throws IOException;
}
