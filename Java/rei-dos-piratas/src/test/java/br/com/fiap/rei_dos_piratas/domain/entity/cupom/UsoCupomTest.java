package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CupomFixture.AGORA;
import static org.assertj.core.api.Assertions.assertThat;

class UsoCupomTest {

    private static UsoCupom uso() {
        return UsoCupom.registrar(3L, 10L, 20L, new BigDecimal("5.00"), AGORA);
    }

    @Test
    void usoRegistradoComecaAtivo() {
        UsoCupom uso = uso();

        assertThat(uso.getId()).isNull();
        assertThat(uso.getCupomId()).isEqualTo(3L);
        assertThat(uso.getPedidoId()).isEqualTo(10L);
        assertThat(uso.getClienteId()).isEqualTo(20L);
        assertThat(uso.getValorDesconto()).isEqualByComparingTo("5.00");
        assertThat(uso.getUsadoEm()).isEqualTo(AGORA);
        assertThat(uso.ativo()).isTrue();
    }

    @Test
    void liberarMarcaOInstanteEDevolveQueLiberou() {
        UsoCupom uso = uso();

        assertThat(uso.liberar(AGORA.plusSeconds(60))).isTrue();

        assertThat(uso.ativo()).isFalse();
        assertThat(uso.getLiberadoEm()).isEqualTo(AGORA.plusSeconds(60));
    }

    @Test
    void liberarDeNovoNaoMudaNada() {
        UsoCupom uso = uso();
        uso.liberar(AGORA.plusSeconds(60));

        assertThat(uso.liberar(AGORA.plusSeconds(120))).isFalse();

        assertThat(uso.getLiberadoEm()).isEqualTo(AGORA.plusSeconds(60));
    }
}
