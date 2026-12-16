package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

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
    void reativarDeixaOCupomAtivo() {
        Cupom cupom = cupom().ativo(false).build();

        cupom.reativar();

        assertThat(cupom.isAtivo()).isTrue();
    }

    private static Cupom gravado(int usos) {
        return cupom().id(7L).usos(usos).funcionarioId(1L).criadoEm(AGORA.minus(Duration.ofDays(2)))
                .grupos(List.of(grupo(regra(CampoRegraCupom.PEDIDO_UF_ENTREGA, OperadorRegraCupom.IGUAL, "SP"))))
                .build();
    }

    @Test
    void edicaoDeCupomSemUsoTrocaTudoMenosIdentidadeEHistorico() {
        Cupom alteracao = cupom().id(null).codigo("NOVOCODIGO").alvo(AlvoDescontoEnum.FRETE).valor(new BigDecimal("50"))
                .usos(99).funcionarioId(2L).criadoEm(AGORA).ativo(false)
                .grupos(List.of(grupo(regra(CampoRegraCupom.PEDIDO_UF_ENTREGA, OperadorRegraCupom.IGUAL, "RJ"))))
                .build();

        Cupom editado = gravado(0).editar(alteracao);

        assertThat(editado.getId()).isEqualTo(7L);
        assertThat(editado.getUsos()).isZero();
        assertThat(editado.getFuncionarioId()).isEqualTo(1L);
        assertThat(editado.getCriadoEm()).isEqualTo(AGORA.minus(Duration.ofDays(2)));
        assertThat(editado.getCodigo()).isEqualTo("NOVOCODIGO");
        assertThat(editado.getAlvo()).isEqualTo(AlvoDescontoEnum.FRETE);
        assertThat(editado.getValor()).isEqualByComparingTo("50");
        assertThat(editado.getGrupos().get(0).getRegras().get(0).getValor()).isEqualTo("RJ");
    }

    @Test
    void cupomUsadoAceitaMudarDescricaoFimDaValidadeELimites() {
        Cupom gravado = gravado(3);
        Cupom alteracao = gravado.toBuilder().id(null).descricao("Nova descrição").validoAte(AGORA.plus(Duration.ofDays(60)))
                .limiteUsos(10).limiteUsosPorCliente(2).build();

        Cupom editado = gravado.editar(alteracao);

        assertThat(editado.getDescricao()).isEqualTo("Nova descrição");
        assertThat(editado.getValidoAte()).isEqualTo(AGORA.plus(Duration.ofDays(60)));
        assertThat(editado.getLimiteUsos()).isEqualTo(10);
        assertThat(editado.getLimiteUsosPorCliente()).isEqualTo(2);
        assertThat(editado.getUsos()).isEqualTo(3);
    }

    @Test
    void edicaoMantemASituacaoAtual() {
        Cupom ativo = gravado(0);
        Cupom inativo = gravado(2).toBuilder().ativo(false).build();

        assertThat(ativo.editar(ativo.toBuilder().id(null).ativo(false).build()).isAtivo()).isTrue();
        assertThat(inativo.editar(inativo.toBuilder().id(null).ativo(true).build()).isAtivo()).isFalse();
    }

    @Test
    void cupomUsadoAceitaAsMesmasCondicoesMesmoSemOsIds() {
        Cupom gravado = gravado(3);
        Cupom alteracao = gravado.toBuilder()
                .grupos(List.of(grupo(regra(CampoRegraCupom.PEDIDO_UF_ENTREGA, OperadorRegraCupom.IGUAL, "SP"))))
                .build();

        assertThatCode(() -> gravado.editar(alteracao)).doesNotThrowAnyException();
    }

    @Test
    void cupomUsadoRecusaMudarODesconto() {
        Cupom gravado = gravado(1);
        String mensagem = "O cupom já foi usado: só é possível alterar a descrição, o fim da validade, os limites "
                + "de uso e a situação. Para mudar o desconto ou as condições, crie outro cupom.";

        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().codigo("OUTRO").build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().alvo(AlvoDescontoEnum.FRETE).build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().valor(new BigDecimal("11")).build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().valorMaximoDesconto(BigDecimal.TEN).build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().validoDe(AGORA).build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
        assertThatThrownBy(() -> gravado.editar(gravado.toBuilder().grupos(List.of(
                grupo(regra(CampoRegraCupom.PEDIDO_UF_ENTREGA, OperadorRegraCupom.IGUAL, "RJ")))).build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
    }

    @Test
    void valorComOutraEscalaNaoContaComoMudanca() {
        Cupom gravado = gravado(1);

        assertThatCode(() -> gravado.editar(gravado.toBuilder().valor(new BigDecimal("10.00")).build()))
                .doesNotThrowAnyException();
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
