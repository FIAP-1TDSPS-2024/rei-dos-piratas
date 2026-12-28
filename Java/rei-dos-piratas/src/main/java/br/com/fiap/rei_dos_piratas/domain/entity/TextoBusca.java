package br.com.fiap.rei_dos_piratas.domain.entity;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Forma comparável de um texto: minúsculas, sem acento e com espaços simples. O mesmo cálculo vale para o que
 * é gravado (PRODUTOS.texto_busca / autor_busca) e para o que o cliente digita; por isso "edicao" acha "Edição".
 */
public final class TextoBusca {

    private TextoBusca() {}

    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                // Só os acentos latinos: os sinais do japonês (が) mudam a letra e ficam
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return Normalizer.normalize(semAcento, Normalizer.Form.NFC)
                .replaceAll("[\\s\\p{Cntrl}]+", " ")
                .trim();
    }

    public static List<String> palavras(String texto) {
        String normalizado = normalizar(texto);
        return normalizado.isEmpty() ? List.of() : List.of(normalizado.split(" "));
    }
}
