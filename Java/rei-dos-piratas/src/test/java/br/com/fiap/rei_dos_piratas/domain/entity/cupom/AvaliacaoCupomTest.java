package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum.ACAO;
import static br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum.DRAMA;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CupomFixture.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Grupos (OU de grupos com E dentro), itens elegíveis e rateio do desconto entre os itens. */
class AvaliacaoCupomTest {

    private static final String NAO_SE_APLICA = "O cupom não se aplica a este pedido.";

    private static Cupom dezPorCento(GrupoRegraCupom... grupos) {
        return cupom().grupos(List.of(grupos)).build();
    }

    private static List<BigDecimal> descontos(Cupom cupom, ContextoCupom contexto) {
        return cupom.aplicar(contexto, AGORA).descontoPorItem();
    }

    @Test
    void grupoSemCondicoesERecusado() {
        assertThatThrownBy(() -> new GrupoRegraCupom(null, 1, List.of()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Cada grupo precisa de ao menos uma condição.");
        assertThatThrownBy(() -> new GrupoRegraCupom(null, 1, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Cada grupo precisa de ao menos uma condição.");
    }

    @Test
    void cupomSemGruposValeParaTodosOsItens() {
        ContextoCupom contexto = contexto(item(ACAO, "50.00", 1), item(DRAMA, "30.00", 1)).build();

        assertThat(descontos(dezPorCento(), contexto)).containsExactly(new BigDecimal("5.00"), new BigDecimal("3.00"));
    }

    @Test
    void regraDePedidoQueFalhaInvalidaOCupom() {
        Cupom cupom = dezPorCento(grupo(regra(PEDIDO_SUBTOTAL, MAIOR_OU_IGUAL, "150")));

        assertThatThrownBy(() -> cupom.aplicar(contexto(item(ACAO, "120.00", 1)).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(NAO_SE_APLICA);
    }

    @Test
    void regrasDeProdutoSelecionamOsItens() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "ACAO")));

        AplicacaoCupom aplicacao = cupom.aplicar(contexto(item(ACAO, "50.00", 1), item(DRAMA, "30.00", 1)).build(),
                AGORA);

        assertThat(aplicacao.descontoPorItem()).containsExactly(new BigDecimal("5.00"), new BigDecimal("0.00"));
        assertThat(aplicacao.descontoItens()).isEqualByComparingTo("5.00");
        assertThat(aplicacao.descontoFrete()).isEqualByComparingTo("0");
    }

    @Test
    void nenhumItemElegivelInvalidaOCupom() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "TERROR")));

        assertThatThrownBy(() -> cupom.aplicar(contexto(item(ACAO, "50.00", 1)).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(NAO_SE_APLICA);
    }

    @Test
    void grupoComUmaCondicaoFalhandoNaoVale() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "ACAO"),
                regra(PEDIDO_SUBTOTAL, MAIOR_OU_IGUAL, "500")));

        assertThatThrownBy(() -> cupom.aplicar(contexto(item(ACAO, "120.00", 1)).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(NAO_SE_APLICA);
    }

    @Test
    void soItensJaEmPromocaoRecebemDesconto() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_EM_PROMOCAO, IGUAL, "true")));
        ItemProdutoPedido emPromocao = item(produto(1L, ACAO, CondicaoEnum.NOVO, "Oda", "40.00", "50.00"), 1);
        ItemProdutoPedido semPrecoOriginal = item(produto(2L, ACAO, CondicaoEnum.NOVO, "Oda", "30.00", null), 1);
        ItemProdutoPedido precoCheio = item(produto(3L, ACAO, CondicaoEnum.NOVO, "Oda", "20.00", "20.00"), 1);

        assertThat(descontos(cupom, contexto(emPromocao, semPrecoOriginal, precoCheio).build()))
                .containsExactly(new BigDecimal("4.00"), new BigDecimal("0.00"), new BigDecimal("0.00"));
    }

    @Test
    void cupomDeAniversarioSoValeNoMesDoAniversario() {
        Cupom cupom = dezPorCento(grupo(regra(CLIENTE_ANIVERSARIANTE_DO_MES, IGUAL, "true")));
        ItemProdutoPedido item = item(ACAO, "50.00", 1);

        assertThat(descontos(cupom, contexto(item).dataNascimentoCliente(LocalDate.of(1990, 12, 3)).build()))
                .containsExactly(new BigDecimal("5.00"));
        assertThatThrownBy(() -> cupom.aplicar(contexto(item).dataNascimentoCliente(LocalDate.of(1990, 1, 3))
                .build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(NAO_SE_APLICA);
    }

    @Test
    void bastaUmGrupoValer() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "TERROR")),
                grupo(regra(PEDIDO_UF_ENTREGA, IGUAL, "SP")));

        assertThat(descontos(cupom, contexto(item(ACAO, "50.00", 1)).build()))
                .containsExactly(new BigDecimal("5.00"));
    }

    @Test
    void nenhumGrupoValendoRecusaOCupom() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "TERROR")),
                grupo(regra(PEDIDO_UF_ENTREGA, IGUAL, "RJ")));

        assertThatThrownBy(() -> cupom.aplicar(contexto(item(ACAO, "50.00", 1)).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(NAO_SE_APLICA);
    }

    @Test
    void itensElegiveisSaoAUniaoDosGruposQueValem() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "ACAO")),
                grupo(regra(PEDIDO_SUBTOTAL, MAIOR_OU_IGUAL, "300")));

        // R$ 120: só o grupo 1 vale, só o item de ação recebe desconto
        assertThat(descontos(cupom, contexto(item(ACAO, "80.00", 1), item(DRAMA, "40.00", 1)).build()))
                .containsExactly(new BigDecimal("8.00"), new BigDecimal("0.00"));
        // R$ 350: o grupo 2 vale e não tem condição de produto, então todos os itens recebem
        assertThat(descontos(cupom, contexto(item(ACAO, "200.00", 1), item(DRAMA, "150.00", 1)).build()))
                .containsExactly(new BigDecimal("20.00"), new BigDecimal("15.00"));
    }

    @Test
    void itemQueAtendeADoisGruposNaoRecebeDescontoEmDobro() {
        Cupom cupom = dezPorCento(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "ACAO")),
                grupo(regra(PRODUTO_CONDICAO, IGUAL, "NOVO")));
        ItemProdutoPedido acaoNovo = item(produto(1L, ACAO, CondicaoEnum.NOVO, "Oda", "100.00", null), 1);
        ItemProdutoPedido dramaUsado = item(produto(2L, DRAMA, CondicaoEnum.USADO, "Oda", "50.00", null), 1);

        AplicacaoCupom aplicacao = cupom.aplicar(contexto(acaoNovo, dramaUsado).build(), AGORA);

        assertThat(aplicacao.descontoPorItem()).containsExactly(new BigDecimal("10.00"), new BigDecimal("0.00"));
        assertThat(aplicacao.descontoTotal()).isEqualByComparingTo("10.00");
    }

    @Test
    void descontoIncideSoSobreOSubtotalDosElegiveis() {
        Cupom cupom = cupom().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).valor(new BigDecimal("100.00"))
                .grupos(List.of(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "ACAO")))).build();

        assertThat(descontos(cupom, contexto(item(ACAO, "30.00", 1), item(DRAMA, "90.00", 1)).build()))
                .containsExactly(new BigDecimal("30.00"), new BigDecimal("0.00"));
    }

    @Test
    void rateioFechaExatamenteNoDescontoComASobraNoUltimoItem() {
        Cupom cupom = cupom().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).valor(new BigDecimal("10.00")).build();

        AplicacaoCupom aplicacao = cupom.aplicar(contexto(item(ACAO, "10.00", 1), item(ACAO, "10.00", 1),
                item(ACAO, "10.00", 1)).build(), AGORA);

        assertThat(aplicacao.descontoPorItem())
                .containsExactly(new BigDecimal("3.33"), new BigDecimal("3.33"), new BigDecimal("3.34"));
        assertThat(aplicacao.descontoItens()).isEqualByComparingTo("10.00");
    }

    @Test
    void rateioConsideraAQuantidadeDoItem() {
        assertThat(descontos(dezPorCento(), contexto(item(ACAO, "25.00", 2), item(ACAO, "50.00", 1)).build()))
                .containsExactly(new BigDecimal("5.00"), new BigDecimal("5.00"));
    }

    @Test
    void rateioPulaItensNaoElegiveisNaSobra() {
        Cupom cupom = cupom().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).valor(new BigDecimal("10.00"))
                .grupos(List.of(grupo(regra(PRODUTO_CATEGORIA, IGUAL, "ACAO")))).build();

        assertThat(descontos(cupom, contexto(item(ACAO, "10.00", 1), item(ACAO, "10.00", 1),
                item(ACAO, "10.00", 1), item(DRAMA, "10.00", 1)).build()))
                .containsExactly(new BigDecimal("3.33"), new BigDecimal("3.33"), new BigDecimal("3.34"),
                        new BigDecimal("0.00"));
    }

    @Test
    void primeiroPedidoDoCliente() {
        Cupom cupom = dezPorCento(grupo(regra(CLIENTE_PEDIDOS_ANTERIORES, IGUAL, "0")));
        ItemProdutoPedido item = item(CategoriaEnum.ACAO, "50.00", 1);

        assertThat(descontos(cupom, contexto(item).pedidosAnterioresCliente(0).build()))
                .containsExactly(new BigDecimal("5.00"));
        assertThatThrownBy(() -> cupom.aplicar(contexto(item).pedidosAnterioresCliente(1).build(), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(NAO_SE_APLICA);
    }
}
