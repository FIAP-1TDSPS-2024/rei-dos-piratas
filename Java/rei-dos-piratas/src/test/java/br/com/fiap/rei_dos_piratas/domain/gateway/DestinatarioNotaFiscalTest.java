package br.com.fiap.rei_dos_piratas.domain.gateway;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DestinatarioNotaFiscalTest {

    @Test
    void toStringNaoExpoeCpfNemEndereco() {
        DestinatarioNotaFiscal destinatario = new DestinatarioNotaFiscal("52998224725", "João Silva",
                "Avenida Paulista", "123", null, "Bela Vista", "3550308", "São Paulo", "SP", "01001000");

        assertThat(destinatario.toString())
                .doesNotContain("52998224725")
                .doesNotContain("Avenida Paulista")
                .doesNotContain("01001000");
    }
}
