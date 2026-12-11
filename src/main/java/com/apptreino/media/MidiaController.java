package com.apptreino.media;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
public class MidiaController {
    private final MidiaService midias;

    public MidiaController(MidiaService midias) {
        this.midias = midias;
    }

    @GetMapping("/midias/treinos/{id}")
    ResponseEntity<List<MidiaService.Material>> listar(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(midias.listar(id, auth));
    }

    @GetMapping("/midias/execucoes/{id}")
    ResponseEntity<List<MidiaService.Material>> listarNaExecucao(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(midias.listarNaExecucao(id, auth));
    }

    @GetMapping("/midias/treinos/{id}/arquivo")
    ResponseEntity<InputStreamResource> abrir(@PathVariable Long id,
            @RequestParam(required = false) Long exercicio, Authentication auth) throws IOException {
        return entregar(midias.abrir(id, exercicio, auth));
    }

    @GetMapping("/midias/execucoes/{id}/arquivo")
    ResponseEntity<InputStreamResource> abrirNaExecucao(@PathVariable Long id,
            @RequestParam(required = false) Long exercicio, Authentication auth) throws IOException {
        return entregar(midias.abrirNaExecucao(id, exercicio, auth));
    }

    @PutMapping(value = "/midias/treinos/{id}/arquivo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<Void> enviar(@PathVariable Long id, @RequestParam(required = false) Long exercicio,
            @RequestParam MultipartFile arquivo, Authentication auth) throws IOException {
        midias.salvar(id, exercicio, arquivo, auth);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/midias/treinos/{id}/arquivo")
    ResponseEntity<Void> remover(@PathVariable Long id,
            @RequestParam(required = false) Long exercicio, Authentication auth) {
        midias.remover(id, exercicio, auth);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<InputStreamResource> entregar(MidiaService.Conteudo midia) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .contentType(MediaType.parseMediaType(midia.material().tipo()))
                .contentLength(midia.material().tamanho()).body(new InputStreamResource(midia.stream()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalida(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("erro", exception.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<Map<String, String>> ausente() {
        return ResponseEntity.status(404).body(Map.of("erro", "Material não encontrado"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> limite() {
        return ResponseEntity.status(413).body(Map.of("erro", "O arquivo ultrapassa 20 MiB"));
    }

    @ExceptionHandler(IOException.class)
    ResponseEntity<Map<String, String>> storageIndisponivel() {
        return ResponseEntity.status(503).body(Map.of("erro", "Armazenamento de materiais indisponível"));
    }
}
