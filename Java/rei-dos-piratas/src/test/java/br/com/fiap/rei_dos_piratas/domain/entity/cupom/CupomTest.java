package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CupomFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CupomTest {

    @Test
    void deveNormalizarOCodigoEmMaiusculasESemEspacos() {
        Cupom cupom = cupom().codigo("  bem vindo10 ").build();

        assertThat(cupom.getCodigo()).isEqualTo("BEMVINDO10");
        assertThat(Cupom.normalizarCodigo(" frete gratis ")).isEqualTo("FRETEGRATIS");
        assertThat(Cupom.normalizarCodigo(null)).isNull();
    }

    @Test
    void cupomSemGruposTemListaVazia() {
        assertThat(cupom().grupos(null).build().getGrupos()).isEmpty();
    }

    @Test
    void deveAceitarCupomAtivoDentroDaValidade() {
        assertThatCode(() -> cupom().build().exigirValidoEm(AGORA)).doesNotThrowAnyException();
    }

    @Test
    void deveAceitarCupomNoInstanteExatoDoInicio() {
        assertThatCode(() -> cupom().validoDe(AGORA).build().exigirValidoEm(AGORA)).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarCupomAntesDoInicio() {
        Cupom cupom = cupom().validoDe(AGORA.plusSeconds(1)).build();

        assertThatThrownBy(() -> cupom.exigirValidoEm(AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom ainda não está valendo.");
    }

    @Test
    void deveRecusarCupomNoInstanteDoFimDaValidade() {
        Cupom cupom = cupom().validoAte(AGORA).build();

        assertThatThrownBy(() -> cupom.exigirValidoEm(AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom expirou.");
    }

    @Test
    void deveRecusarCupomInativo() {
        Cupom cupom = cupom().ativo(false).build();

        assertThatThrownBy(() -> cupom.exigirValidoEm(AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom não está ativo.");
    }

    @Test
    void deveRecusarCupomEsgotado() {
        Cupom cupom = cupom().limiteUsos(5).usos(5).build();

        assertThat(cupom.esgotado()).isTrue();
        assertThatThrownBy(() -> cupom.exigirValidoEm(AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom esgotou.");
    }

    @Test
    void cupomSemLimiteDeUsosNuncaEsgota() {
        assertThat(cupom().limiteUsos(null).usos(1000).build().esgotado()).isFalse();
    }

    @Test
    void cupomAbaixoDoLimiteNaoEstaEsgotado() {
        assertThat(cupom().limiteUsos(5).usos(4).build().esgotado()).isFalse();
    }

    @Test
    void desativarDeixaOCupomInativo() {
        Cupom cupom = cupom().build();

        cupom.desativar();

        assertThat(cupom.isAtivo()).isFalse();
    }

    @Test
    void descontoPercentualArredondaEmCentavos() {
        assertThat(cupom().valor(new BigDecimal("10")).build().calcularDesconto(new BigDecimal("59.90")))
                .isEqualByComparingTo("5.99");
        assertThat(cupom().valor(new BigDecimal("15")).build().calcularDesconto(new BigDecimal("33.33")))
                .isEqualTo(new BigDecimal("5.00"));
    }

    @Test
    void descontoPercentualRespeitaOTeto() {
        Cupom cupom = cupom().valor(new BigDecimal("50")).valorMaximoDesconto(new BigDecimal("100.00")).build();

        assertThat(cupom.calcularDesconto(new BigDecimal("300.00"))).isEqualByComparingTo("100.00");
        assertThat(cupom.calcularDesconto(new BigDecimal("150.00"))).isEqualByComparingTo("75.00");
    }

    @Test
    void descontoFixoNuncaPassaDaBase() {
        Cupom cupom = cupom().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).valor(new BigDecimal("20.00")).build();

        assertThat(cupom.calcularDesconto(new BigDecimal("15.00"))).isEqualByComparingTo("15.00");
        assertThat(cupom.calcularDesconto(new BigDecimal("100.00"))).isEqualByComparingTo("20.00");
    }

    @Test
    void descontoSobreBaseZeroEZero() {
        assertThat(cupom().build().calcularDesconto(BigDecimal.ZERO)).isEqualByComparingTo("0");
    }

    @Test
    void aplicarRecusaCupomForaDaValidade() {
        Cupom cupom = cupom().validoAte(AGORA.minus(Duration.ofHours(1))).build();

        assertThatThrownBy(() -> cupom.aplicar(contexto(item(CategoriaEnum.ACAO, "50.00", 1)).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom expirou.");
    }

    @Test
    void cupomDeFreteGratisZeraOFreteSemTocarNosItens() {
        Cupom cupom = cupom().alvo(AlvoDescontoEnum.FRETE).valor(new BigDecimal("100")).build();

        AplicacaoCupom aplicacao = cupom.aplicar(contexto(item(CategoriaEnum.ACAO, "50.00", 1))
                .valorFrete(new BigDecimal("23.40")).build(), AGORA);

        assertThat(aplicacao.descontoFrete()).isEqualByComparingTo("23.40");
        assertThat(aplicacao.descontoPorItem()).containsExactly(new BigDecimal("0.00"));
        assertThat(aplicacao.descontoItens()).isEqualByComparingTo("0");
        assertThat(aplicacao.descontoTotal()).isEqualByComparingTo("23.40");
    }

    @Test
    void cupomDeFreteComValorFixoParaNoValorDoFrete() {
        Cupom cupom = cupom().alvo(AlvoDescontoEnum.FRETE).tipoDesconto(TipoDescontoEnum.VALOR_FIXO)
                .valor(new BigDecimal("10.00")).build();

        AplicacaoCupom aplicacao = cupom.aplicar(contexto(item(CategoriaEnum.ACAO, "50.00", 1))
                .valorFrete(new BigDecimal("7.50")).build(), AGORA);

        assertThat(aplicacao.descontoFrete()).isEqualByComparingTo("7.50");
    }

    @Test
    void cupomDeFreteNaoSeAplicaAPedidoSemFrete() {
        Cupom cupom = cupom().alvo(AlvoDescontoEnum.FRETE).valor(new BigDecimal("100")).build();

        assertThatThrownBy(() -> cupom.aplicar(contexto(item(CategoriaEnum.ACAO, "50.00", 1))
                .valorFrete(BigDecimal.ZERO).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom não se aplica a este pedido.");
    }
}
