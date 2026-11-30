package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.file_upload;

import br.com.fiap.rei_dos_piratas.domain.exceptions.ArmazenamentoArquivoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayArquivo;
import io.awspring.cloud.s3.ObjectMetadata;
import io.awspring.cloud.s3.S3Exception;
import io.awspring.cloud.s3.S3Template;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.exception.SdkException;

import java.io.ByteArrayInputStream;
import java.net.URL;
import java.time.Duration;
import java.util.function.Supplier;

/**
 * Adaptador do S3 (Spring Cloud AWS) para a porta {@link GatewayArquivo}, um por bucket (imagens de produto,
 * notas fiscais). Erros do SDK viram {@link ArmazenamentoArquivoException} (502) com mensagem para o usuário;
 * o detalhe técnico fica só no log. Nunca loga a URL assinada (ela dá acesso ao objeto enquanto valer).
 */
@Slf4j
public class GatewayUploadArquivo implements GatewayArquivo {

    private final S3Template s3Template;
    private final String bucketName;
    private final String descricao;
    private final String variavelBucket;

    /** Bucket das imagens de produto. */
    public GatewayUploadArquivo(S3Template s3Template, String bucketName) {
        this(s3Template, bucketName, "imagens", "S3_BUCKET_NAME_PRODUTOS");
    }

    /**
     * @param descricao o que o bucket guarda, para as mensagens (ex.: "notas fiscais")
     * @param variavelBucket variável de ambiente do bucket, para o log de configuração ausente
     */
    public GatewayUploadArquivo(S3Template s3Template, String bucketName, String descricao, String variavelBucket) {
        this.s3Template = s3Template;
        this.bucketName = bucketName;
        this.descricao = descricao;
        this.variavelBucket = variavelBucket;
    }

    @Override
    public URL gerarUrlPreAssinadaUpload(String key, String contentType, Duration validade) {
        // Com o Content-Type na assinatura, o S3 recusa um PUT com outro tipo de arquivo
        return executar("assinar upload", () -> s3Template.createSignedPutURL(bucket(), key, validade, null, contentType));
    }

    @Override
    public URL gerarUrlPreAssinadaVisualizacao(String key, Duration validade) {
        return executar("assinar visualização", () -> s3Template.createSignedGetURL(bucket(), key, validade));
    }

    @Override
    public boolean existe(String key) {
        return executar("consultar objeto", () -> s3Template.objectExists(bucket(), key));
    }

    @Override
    public void salvar(String key, byte[] conteudo, String contentType) {
        String bucket = bucket();
        executar("gravar objeto", () -> s3Template.upload(bucket, key, new ByteArrayInputStream(conteudo),
                ObjectMetadata.builder().contentType(contentType).build()));
    }

    private String bucket() {
        if (bucketName == null || bucketName.isBlank()) {
            log.error("[S3] Bucket de {} não configurado ({})", descricao, variavelBucket);
            throw new ArmazenamentoArquivoException("Armazenamento de " + descricao + " não configurado. Avise o suporte.");
        }
        return bucketName;
    }

    private <T> T executar(String operacao, Supplier<T> chamada) {
        try {
            return chamada.get();
        } catch (SdkException | S3Exception e) {
            log.error("[S3] Falha ao {} ({}): {}", operacao, descricao, e.getClass().getSimpleName());
            throw new ArmazenamentoArquivoException("Não foi possível acessar o armazenamento de " + descricao
                    + " agora. Tente novamente em instantes.");
        }
    }
}
