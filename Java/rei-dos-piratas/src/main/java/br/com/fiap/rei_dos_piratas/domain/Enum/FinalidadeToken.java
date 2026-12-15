package br.com.fiap.rei_dos_piratas.domain.Enum;

import java.time.Duration;

/** Para que serve um token de uso unico enviado ao usuario por e-mail, com a validade de cada um. */
public enum FinalidadeToken {
    CONFIRMACAO_EMAIL(Duration.ofHours(24)),
    REDEFINICAO_SENHA(Duration.ofMinutes(60));

    private final Duration validade;

    FinalidadeToken(Duration validade) {
        this.validade = validade;
    }

    public Duration validade() {
        return validade;
    }
}
