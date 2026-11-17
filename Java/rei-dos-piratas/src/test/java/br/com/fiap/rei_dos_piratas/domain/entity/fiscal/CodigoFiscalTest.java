package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** O id é o número oficial; o código da nota recupera os zeros à esquerda. */
class CodigoFiscalTest {

    @Test
    void ncmTemOitoDigitos() {
        assertThat(new Ncm(49030000L, "Álbuns infantis", null).codigo()).isEqualTo("49030000");
        assertThat(new Ncm(1012100L, "Cavalos reprodutores", null).codigo()).isEqualTo("01012100");
    }

    @Test
    void cestTemSeteDigitos() {
        assertThat(new Cest(100100L, "Exemplo", null).codigo()).isEqualTo("0100100");
    }

    @Test
    void cfopTemQuatroDigitos() {
        assertThat(new Cfop(5102L, "Venda de mercadoria", null).codigo()).isEqualTo("5102");
    }

    @Test
    void csosnTemTresDigitos() {
        assertThat(new Csosn(102L, "Sem permissão de crédito", null).codigo()).isEqualTo("102");
    }

    @Test
    void cstDePisCofinsTemDoisDigitos() {
        assertThat(new CstPisCofins(1L, "Alíquota básica", null).codigo()).isEqualTo("01");
        assertThat(new CstPisCofins(49L, "Outras operações de saída", null).codigo()).isEqualTo("49");
    }

    @Test
    void origemTemUmDigito() {
        assertThat(new OrigemMercadoria(0L, "Nacional", null).codigo()).isEqualTo("0");
    }
}
