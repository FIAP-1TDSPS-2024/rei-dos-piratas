package br.com.fiap.rei_dos_piratas.domain.gateway;

import java.util.List;

/** O que o provedor de e-mail envia: corpo em HTML e anexos opcionais. */
public record MensagemEmail(String destino, String assunto, String html, List<AnexoEmail> anexos) {

    public MensagemEmail {
        anexos = anexos == null ? List.of() : List.copyOf(anexos);
    }

    /** Endereco e corpo sao dados pessoais: ficam fora do toString. */
    @Override
    public String toString() {
        return "MensagemEmail[anexos=" + anexos.size() + "]";
    }
}
