package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.file_upload;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import br.com.fiap.rei_dos_piratas.domain.entity.DimensoesImagem;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ArmazenamentoArquivoException;
import io.awspring.cloud.s3.S3Exception;
import io.awspring.cloud.s3.S3Resource;
import io.awspring.cloud.s3.S3Template;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkClientException;

import javax.imageio.ImageIO;
import javax.net.ssl.SSLHandshakeException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.cert.CertificateException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Adaptador do S3: assina com o Content-Type e traduz falhas do SDK em exceção de domínio. */
class GatewayUploadArquivoTest {

    private static final String KEY = "produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.png";
    private static final Duration CINCO_MIN = Duration.ofMinutes(5);

    private final S3Template s3 = mock(S3Template.class);
    private final GatewayUploadArquivo gateway = new GatewayUploadArquivo(s3, "bucket-produtos");

    @Test
    void urlDeUploadEhAssinadaComOContentTypeDoArquivo() throws Exception {
        URL assinada = new URL("https://bucket-produtos.s3.amazonaws.com/" + KEY + "?X-Amz-Signature=abc");
        when(s3.createSignedPutURL("bucket-produtos", KEY, CINCO_MIN, null, "image/png")).thenReturn(assinada);

        assertThat(gateway.gerarUrlPreAssinadaUpload(KEY, "image/png", CINCO_MIN)).isEqualTo(assinada);
    }

    @Test
    void dimensoesSaoLidasDoObjetoNoBucketEOConteudoEhFechado() throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(640, 900, BufferedImage.TYPE_INT_RGB), "png", png);
        AtomicBoolean fechado = new AtomicBoolean();
        InputStream conteudo = new ByteArrayInputStream(png.toByteArray()) {
            @Override
            public void close() {
                fechado.set(true);
            }
        };
        S3Resource objeto = mock(S3Resource.class);
        when(objeto.getInputStream()).thenReturn(conteudo);
        when(s3.download("bucket-produtos", KEY)).thenReturn(objeto);

        assertThat(gateway.dimensoesDaImagem(KEY)).contains(new DimensoesImagem(640, 900));
        assertThat(fechado).isTrue();
    }

    @Test
    void falhaDoSdkAoAssinarUploadViraExcecaoDeDominio() {
        when(s3.createSignedPutURL(any(), any(), any(), any(), any()))
                .thenThrow(SdkClientException.create("Unable to load credentials"));

        assertThatThrownBy(() -> gateway.gerarUrlPreAssinadaUpload(KEY, "image/png", CINCO_MIN))
                .isInstanceOf(ArmazenamentoArquivoException.class)
                .hasMessageNotContaining("credentials");
    }

    @Test
    void falhaAoBaixarAImagemViraExcecaoDeDominio() throws Exception {
        when(s3.download(any(), any())).thenThrow(new S3Exception("erro", new RuntimeException()));
        assertThatThrownBy(() -> gateway.dimensoesDaImagem(KEY)).isInstanceOf(ArmazenamentoArquivoException.class);

        S3Resource objeto = mock(S3Resource.class);
        when(objeto.getInputStream()).thenThrow(new IOException("conexão perdida"));
        doReturn(objeto).when(s3).download(any(), any());
        assertThatThrownBy(() -> gateway.dimensoesDaImagem(KEY)).isInstanceOf(ArmazenamentoArquivoException.class);
    }

    @Test
    void existeConsultaOObjetoNoBucket() {
        when(s3.objectExists("bucket-produtos", KEY)).thenReturn(true);

        assertThat(gateway.existe(KEY)).isTrue();
    }

    @Test
    void falhaAoConsultarExistenciaViraExcecaoDeDominio() {
        when(s3.objectExists(any(), any())).thenThrow(SdkClientException.create("timeout"));

        assertThatThrownBy(() -> gateway.existe(KEY)).isInstanceOf(ArmazenamentoArquivoException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void bucketNaoConfiguradoFalhaSemChamarOS3(String bucket) {
        GatewayUploadArquivo semBucket = new GatewayUploadArquivo(s3, bucket);

        assertThatThrownBy(() -> semBucket.gerarUrlPreAssinadaUpload(KEY, "image/png", CINCO_MIN))
                .isInstanceOf(ArmazenamentoArquivoException.class)
                .hasMessageContaining("não configurado");
        assertThatThrownBy(() -> semBucket.dimensoesDaImagem(KEY))
                .isInstanceOf(ArmazenamentoArquivoException.class);
        assertThatThrownBy(() -> semBucket.existe(KEY)).isInstanceOf(ArmazenamentoArquivoException.class);
        verifyNoInteractions(s3);
    }

    @Test
    void salvarEnviaOConteudoAoBucketComOContentType() throws Exception {
        byte[] conteudo = "<nfeProc/>".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        gateway.salvar("notas-fiscais/2026/nota.xml", conteudo, "application/xml");

        org.mockito.ArgumentCaptor<java.io.InputStream> corpo = org.mockito.ArgumentCaptor.forClass(java.io.InputStream.class);
        org.mockito.ArgumentCaptor<io.awspring.cloud.s3.ObjectMetadata> metadados =
                org.mockito.ArgumentCaptor.forClass(io.awspring.cloud.s3.ObjectMetadata.class);
        verify(s3).upload(eq("bucket-produtos"), eq("notas-fiscais/2026/nota.xml"), corpo.capture(), metadados.capture());
        assertThat(corpo.getValue().readAllBytes()).isEqualTo(conteudo);
        assertThat(metadados.getValue().getContentType()).isEqualTo("application/xml");
    }

    @Test
    void falhaAoSalvarViraExcecaoDeDominio() {
        when(s3.upload(any(), any(), any(), any())).thenThrow(SdkClientException.create("timeout"));

        assertThatThrownBy(() -> gateway.salvar("notas-fiscais/2026/nota.xml", new byte[]{1}, "application/xml"))
                .isInstanceOf(ArmazenamentoArquivoException.class);
    }

    @Test
    void mensagemDeIndisponibilidadeUsaADescricaoDoArmazenamento() {
        GatewayUploadArquivo notas = new GatewayUploadArquivo(s3, "bucket-notas", "notas fiscais", "S3_BUCKET_NAME_NOTAS_FISCAIS");
        when(s3.objectExists(any(), any())).thenThrow(SdkClientException.create("timeout"));

        assertThatThrownBy(() -> notas.existe("notas-fiscais/2026/nota.xml"))
                .isInstanceOf(ArmazenamentoArquivoException.class)
                .hasMessageContaining("notas fiscais");
    }

    @Test
    void logDaFalhaTrazOTipoDaCausaOriginalSemMensagemNemChave() {
        SSLHandshakeException tls = new SSLHandshakeException("falha em https://bucket/" + KEY + "?X-Amz-Signature=abc");
        tls.initCause(new CertificateException("certificado de " + KEY));
        when(s3.objectExists(any(), any())).thenThrow(SdkClientException.create("url " + KEY, tls));

        String mensagem = logDaFalhaAoConsultar();

        assertThat(mensagem).contains("SdkClientException", "CertificateException")
                .doesNotContain(KEY).doesNotContain("Signature").doesNotContain("https://");
    }

    @Test
    void logDaFalhaSemCausaTrazSoAExcecaoDoSdk() {
        when(s3.objectExists(any(), any())).thenThrow(SdkClientException.create("timeout"));

        assertThat(logDaFalhaAoConsultar()).endsWith(": SdkClientException");
    }

    private String logDaFalhaAoConsultar() {
        Logger logger = (Logger) LoggerFactory.getLogger(GatewayUploadArquivo.class);
        ListAppender<ILoggingEvent> registros = new ListAppender<>();
        registros.start();
        logger.addAppender(registros);
        try {
            assertThatThrownBy(() -> gateway.existe(KEY)).isInstanceOf(ArmazenamentoArquivoException.class);
        } finally {
            logger.detachAppender(registros);
        }
        List<ILoggingEvent> eventos = registros.list;
        assertThat(eventos).hasSize(1);
        assertThat(eventos.get(0).getThrowableProxy()).isNull();
        return eventos.get(0).getFormattedMessage();
    }
}
