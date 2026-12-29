package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.entity.DimensoesImagem;

import java.net.URL;
import java.time.Duration;
import java.util.Optional;

/**
 * Porta para o armazenamento de arquivos (hoje o S3). Falhas do fornecedor ou armazenamento
 * não configurado chegam como {@code ArmazenamentoArquivoException}.
 */
public interface GatewayArquivo {

    /** URL para o navegador enviar o arquivo direto ao armazenamento (PUT), presa ao Content-Type informado. */
    URL gerarUrlPreAssinadaUpload(String key, String contentType, Duration validade);

    /** Largura e altura da imagem gravada na key; vazio se o conteúdo não for uma imagem PNG, JPEG ou WEBP. */
    Optional<DimensoesImagem> dimensoesDaImagem(String key);

    /** Se o arquivo da key já foi enviado. */
    boolean existe(String key);

    /** Grava o arquivo na key (substitui se já existir). */
    void salvar(String key, byte[] conteudo, String contentType);
}
