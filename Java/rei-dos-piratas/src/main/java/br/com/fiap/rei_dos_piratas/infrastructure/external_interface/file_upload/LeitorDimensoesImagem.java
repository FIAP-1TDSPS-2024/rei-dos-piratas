package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.file_upload;

import br.com.fiap.rei_dos_piratas.domain.entity.DimensoesImagem;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Lê largura e altura pelo cabeçalho, sem decodificar a imagem: não gasta memória com os pixels e cobre o WEBP, que
 * o ImageIO do Java não lê. Vazio se o conteúdo não for PNG, JPEG ou WEBP, ou se vier cortado.
 */
final class LeitorDimensoesImagem {

    private static final long ASSINATURA_PNG = 0x89504E470D0A1A0AL;

    private LeitorDimensoesImagem() {
    }

    static Optional<DimensoesImagem> ler(InputStream conteudo) throws IOException {
        DataInputStream dados = new DataInputStream(new BufferedInputStream(conteudo));
        dados.mark(8);
        try {
            long inicio = dados.readLong();
            if (inicio == ASSINATURA_PNG) {
                return png(dados);
            }
            if (inicio >>> 48 == 0xFFD8) {
                dados.reset();
                dados.skipNBytes(2);
                return jpeg(dados);
            }
            if (inicio >>> 32 == 0x52494646) { // "RIFF"
                return webp(dados);
            }
            return Optional.empty();
        } catch (EOFException e) {
            return Optional.empty();
        }
    }

    private static Optional<DimensoesImagem> png(DataInputStream dados) throws IOException {
        dados.skipNBytes(4);
        return "IHDR".equals(texto(dados)) ? dimensoes(dados.readInt(), dados.readInt()) : Optional.empty();
    }

    /** Pula os blocos (EXIF, perfil de cor...) até o SOF, que traz o tamanho. */
    private static Optional<DimensoesImagem> jpeg(DataInputStream dados) throws IOException {
        while (dados.readUnsignedByte() == 0xFF) {
            int marcador = dados.readUnsignedByte();
            while (marcador == 0xFF) {
                marcador = dados.readUnsignedByte();
            }
            if (marcador == 0xD9 || marcador == 0xDA) { // fim da imagem ou início dos pixels: não houve SOF
                return Optional.empty();
            }
            int tamanho = dados.readUnsignedShort();
            // C4, C8 e CC estão na mesma faixa, mas não são SOF
            if (marcador >= 0xC0 && marcador <= 0xCF && marcador != 0xC4 && marcador != 0xC8 && marcador != 0xCC) {
                dados.skipNBytes(1);
                int altura = dados.readUnsignedShort();
                return dimensoes(dados.readUnsignedShort(), altura);
            }
            dados.skipNBytes(Math.max(0, tamanho - 2));
        }
        return Optional.empty();
    }

    private static Optional<DimensoesImagem> webp(DataInputStream dados) throws IOException {
        if (!"WEBP".equals(texto(dados))) {
            return Optional.empty();
        }
        String bloco = texto(dados);
        dados.skipNBytes(4);
        switch (bloco) {
            case "VP8 " -> {
                dados.skipNBytes(6);
                return dimensoes(littleEndian(dados, 2) & 0x3FFF, littleEndian(dados, 2) & 0x3FFF);
            }
            case "VP8L" -> {
                dados.skipNBytes(1);
                int bits = littleEndian(dados, 4);
                return dimensoes((bits & 0x3FFF) + 1, (bits >>> 14 & 0x3FFF) + 1);
            }
            case "VP8X" -> {
                dados.skipNBytes(4);
                return dimensoes(littleEndian(dados, 3) + 1, littleEndian(dados, 3) + 1);
            }
            default -> {
                return Optional.empty();
            }
        }
    }

    private static Optional<DimensoesImagem> dimensoes(int largura, int altura) {
        return largura > 0 && altura > 0 ? Optional.of(new DimensoesImagem(largura, altura)) : Optional.empty();
    }

    private static String texto(DataInputStream dados) throws IOException {
        byte[] bytes = new byte[4];
        dados.readFully(bytes);
        return new String(bytes, StandardCharsets.US_ASCII);
    }

    private static int littleEndian(DataInputStream dados, int bytes) throws IOException {
        int valor = 0;
        for (int i = 0; i < bytes; i++) {
            valor |= dados.readUnsignedByte() << (8 * i);
        }
        return valor;
    }
}
