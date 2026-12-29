package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.file_upload;

import br.com.fiap.rei_dos_piratas.domain.entity.DimensoesImagem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PNG e JPEG de verdade (ImageIO); WEBP pelos cabeçalhos da especificação, porque o Java não grava WEBP. */
class LeitorDimensoesImagemTest {

    @ParameterizedTest
    @CsvSource({"png,640,900", "jpg,640,900", "png,1,1", "jpg,3000,70"})
    void leLarguraEAlturaDePngEJpeg(String formato, int largura, int altura) throws Exception {
        assertThat(ler(imagem(formato, largura, altura))).contains(new DimensoesImagem(largura, altura));
    }

    @Test
    void jpegComMetadadosAntesDoTamanhoEhLido() throws Exception {
        byte[] jpeg = imagem("jpg", 640, 900);
        ByteArrayOutputStream comExif = new ByteArrayOutputStream();
        comExif.write(jpeg, 0, 2);
        // Bloco APP1 (EXIF) grande, com bytes que parecem um marcador de tamanho
        byte[] exif = new byte[60000];
        Arrays.fill(exif, (byte) 0xC0);
        comExif.write(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) ((exif.length + 2) >> 8), (byte) (exif.length + 2)});
        comExif.write(exif);
        comExif.write(jpeg, 2, jpeg.length - 2);

        assertThat(ler(comExif.toByteArray())).contains(new DimensoesImagem(640, 900));
    }

    @Test
    void leOsTresFormatosDeWebp() throws Exception {
        // 640 = 0x280, 900 = 0x384
        assertThat(ler(webp("VP8 ", "0000009d012a80028403"))).contains(new DimensoesImagem(640, 900));
        // (640 - 1) | (900 - 1) << 14 = 0x00E0C27F, em little-endian
        assertThat(ler(webp("VP8L", "2f7fc2e000"))).contains(new DimensoesImagem(640, 900));
        assertThat(ler(webp("VP8X", "000000007f0200830300"))).contains(new DimensoesImagem(640, 900));
    }

    @Test
    void conteudoQueNaoEhImagemOuVeioCortadoNaoTemDimensoes() throws Exception {
        assertThat(ler("<html>nao sou uma imagem</html>".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(ler(new byte[0])).isEmpty();
        assertThat(ler(Arrays.copyOf(imagem("png", 640, 900), 18))).isEmpty();
        assertThat(ler(Arrays.copyOf(imagem("jpg", 640, 900), 10))).isEmpty();
        assertThat(ler(webp("ABCD", "0000000000000000000000"))).isEmpty();
    }

    @Test
    void falhaDeLeituraSobe() {
        InputStream quebrado = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("conexão perdida");
            }
        };

        assertThatThrownBy(() -> LeitorDimensoesImagem.ler(quebrado)).isInstanceOf(IOException.class);
    }

    private static Optional<DimensoesImagem> ler(byte[] conteudo) throws IOException {
        return LeitorDimensoesImagem.ler(new ByteArrayInputStream(conteudo));
    }

    private static byte[] imagem(String formato, int largura, int altura) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        assertThat(ImageIO.write(new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB), formato, saida)).isTrue();
        return saida.toByteArray();
    }

    private static byte[] webp(String bloco, String dadosHex) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        saida.write("RIFF".getBytes(StandardCharsets.US_ASCII));
        saida.write(new byte[4]);
        saida.write(("WEBP" + bloco).getBytes(StandardCharsets.US_ASCII));
        saida.write(new byte[4]);
        saida.write(HexFormat.of().parseHex(dadosHex));
        return saida.toByteArray();
    }
}
