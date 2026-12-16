package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Dados de teste dos cupons. Datas fixas: nada depende do relógio nem do fuso da máquina. */
final class CupomFixture {
    static final Instant AGORA = Instant.parse("2026-12-16T15:00:00Z");

    private CupomFixture() {
    }

    static Cupom.CupomBuilder cupom() {
        return Cupom.builder()
                .codigo("BEMVINDO10")
                .descricao("Boas-vindas")
                .alvo(AlvoDescontoEnum.ITENS)
                .tipoDesconto(TipoDescontoEnum.PERCENTUAL)
                .valor(new BigDecimal("10"))
                .validoDe(AGORA.minus(Duration.ofDays(1)))
                .validoAte(AGORA.plus(Duration.ofDays(1)))
                .ativo(true)
                .funcionarioId(1L)
                .criadoEm(AGORA.minus(Duration.ofDays(2)))
                .grupos(List.of());
    }

    static Produto produto(Long id, CategoriaEnum categoria, CondicaoEnum condicao, String autor, String preco,
                           String precoOriginal) {
        Produto produto = new Produto();
        produto.setId(id);
        produto.setCategoria(categoria);
        produto.setCondicao(condicao);
        produto.setAutor(autor);
        produto.setPreco(new BigDecimal(preco));
        produto.setPrecoOriginal(precoOriginal == null ? null : new BigDecimal(precoOriginal));
        return produto;
    }

    static ItemProdutoPedido item(CategoriaEnum categoria, String preco, int quantidade) {
        return new ItemProdutoPedido(produto(1L, categoria, CondicaoEnum.NOVO, "Eiichiro Oda", preco, null),
                quantidade);
    }

    static ItemProdutoPedido item(Produto produto, int quantidade) {
        return new ItemProdutoPedido(produto, quantidade);
    }

    static ContextoCupom.ContextoCupomBuilder contexto(ItemProdutoPedido... itens) {
        return ContextoCupom.builder()
                .itens(List.of(itens))
                .valorFrete(new BigDecimal("20.00"))
                .formaPagamento(TipoPagamentoEnum.PIX)
                .ufEntrega("SP")
                .servicoEntrega(1L)
                .dataPedido(LocalDate.of(2026, 12, 16))
                .dataCadastroCliente(LocalDate.of(2026, 6, 1))
                .dataNascimentoCliente(LocalDate.of(1990, 12, 3))
                .pedidosAnterioresCliente(0)
                .emailConfirmadoCliente(true);
    }

    static GrupoRegraCupom grupo(RegraCupom... regras) {
        return new GrupoRegraCupom(null, 1, List.of(regras));
    }

    static RegraCupom regra(CampoRegraCupom campo, OperadorRegraCupom operador, String valor) {
        return RegraCupom.comValor(campo, operador, valor);
    }
}
