package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Resposta HTTP do DANFE: PDF como anexo, sem cache (o documento traz dados pessoais do cliente). */
public final class DanfeResposta {

    public static ResponseEntity<byte[]> pdf(Long pedidoId, byte[] conteudo) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("danfe-pedido-" + pedidoId + ".pdf").build().toString())
                .cacheControl(CacheControl.noStore())
                .body(conteudo);
    }

    private DanfeResposta() {}
}
