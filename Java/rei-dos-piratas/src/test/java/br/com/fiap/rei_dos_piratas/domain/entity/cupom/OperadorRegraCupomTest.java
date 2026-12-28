package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CupomFixture.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Avaliação de cada operador com os tipos de dado que ele aceita, incluindo as bordas. */
class OperadorRegraCupomTest {

    private static final ItemProdutoPedido ITEM = item(
            produto(7L, CategoriaEnum.AVENTURA, CondicaoEnum.USADO, "Eiichiro Oda", "40.00", null), 2);

    /** Pedido com um item de R$ 40,00 x 2: subtotal R$ 80,00. */
    private static ContextoCupom contexto() {
        return CupomFixture.contexto(ITEM).build();
    }

    private static boolean avalia(CampoRegraCupom campo, OperadorRegraCupom operador, String valor) {
        return regra(campo, operador, valor).avaliar(contexto(), ITEM);
    }

    @ParameterizedTest
    @CsvSource({
            "IGUAL, 80, true", "IGUAL, 80.00, true", "IGUAL, 80.01, false",
            "DIFERENTE, 80.00, false", "DIFERENTE, 79, true",
            "MAIOR, 79.99, true", "MAIOR, 80, false",
            "MAIOR_OU_IGUAL, 80, true", "MAIOR_OU_IGUAL, 80.01, false",
            "MENOR, 80.01, true", "MENOR, 80, false",
            "MENOR_OU_IGUAL, 80, true", "MENOR_OU_IGUAL, 79.99, false"
    })
    void comparaNumerosSemDependerDaEscala(OperadorRegraCupom operador, String valor, boolean esperado) {
        assertThat(avalia(PEDIDO_SUBTOTAL, operador, valor)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"'80;100', true", "'50;80', true", "'80.01;100', false", "'10;79.99', false"})
    void entreIncluiAsBordas(String valor, boolean esperado) {
        assertThat(avalia(PEDIDO_SUBTOTAL, ENTRE, valor)).isEqualTo(esperado);
    }

    /** Produto de AVENTURA (principal) que também é ACAO. */
    @ParameterizedTest
    @CsvSource({
            "IGUAL, ACAO, true", "IGUAL, acao, true", "IGUAL, AVENTURA, true", "IGUAL, DRAMA, false",
            "DIFERENTE, ACAO, false", "DIFERENTE, DRAMA, true",
            "EM_LISTA, DRAMA;ACAO, true", "EM_LISTA, DRAMA;ESPORTE, false",
            "FORA_DA_LISTA, DRAMA;ACAO, false", "FORA_DA_LISTA, DRAMA;ESPORTE, true"
    })
    void generoOlhaTodosOsGenerosDoProduto(OperadorRegraCupom operador, String valor, boolean esperado) {
        Produto produto = produto(7L, CategoriaEnum.AVENTURA, CondicaoEnum.NOVO, "Oda", "40.00", null);
        produto.setGeneros(List.of(new Genero(1L, "ACAO", "Ação"), new Genero(2L, "AVENTURA", "Aventura")));

        assertThat(regra(PRODUTO_GENERO, operador, valor).avaliar(contexto(), item(produto, 1))).isEqualTo(esperado);
    }

    @Test
    void quantidadeDeItensContaUnidades() {
        assertThat(avalia(PEDIDO_QUANTIDADE_ITENS, IGUAL, "2")).isTrue();
    }

    @Test
    void textoNaoDiferenciaMaiusculas() {
        assertThat(avalia(PEDIDO_UF_ENTREGA, IGUAL, "sp")).isTrue();
        assertThat(avalia(PEDIDO_UF_ENTREGA, DIFERENTE, "Sp")).isFalse();
        assertThat(avalia(PRODUTO_AUTOR, CONTEM, "oda")).isTrue();
        assertThat(avalia(PRODUTO_AUTOR, CONTEM, "toriyama")).isFalse();
    }

    @Test
    void listaDeTextoNaoDiferenciaMaiusculas() {
        assertThat(avalia(PEDIDO_UF_ENTREGA, EM_LISTA, "rj;sp")).isTrue();
        assertThat(avalia(PEDIDO_UF_ENTREGA, FORA_DA_LISTA, "RJ;MG")).isTrue();
    }

    @Test
    void comparaEnums() {
        assertThat(avalia(PRODUTO_CATEGORIA, IGUAL, "AVENTURA")).isTrue();
        assertThat(avalia(PRODUTO_CONDICAO, DIFERENTE, "NOVO")).isTrue();
        assertThat(avalia(PEDIDO_FORMA_PAGAMENTO, EM_LISTA, "PIX;BOLETO")).isTrue();
        assertThat(avalia(PEDIDO_FORMA_PAGAMENTO, FORA_DA_LISTA, "PIX;BOLETO")).isFalse();
    }

    @Test
    void produtoEspecificoPeloId() {
        assertThat(avalia(PRODUTO_ID, EM_LISTA, "3;7")).isTrue();
        assertThat(avalia(PRODUTO_ID, EM_LISTA, "3;8")).isFalse();
    }

    @Test
    void comparaDatas() {
        assertThat(avalia(CLIENTE_DATA_CADASTRO, MAIOR_OU_IGUAL, "2026-06-01")).isTrue();
        assertThat(avalia(CLIENTE_DATA_CADASTRO, MAIOR, "2026-06-01")).isFalse();
        assertThat(avalia(PEDIDO_DATA, ENTRE, "2026-12-01;2026-12-31")).isTrue();
        assertThat(avalia(PEDIDO_DATA, EM_LISTA, "2026-12-24;2026-12-16")).isTrue();
    }

    @Test
    void comparaBooleanos() {
        assertThat(avalia(CLIENTE_EMAIL_CONFIRMADO, IGUAL, "true")).isTrue();
        assertThat(avalia(CLIENTE_EMAIL_CONFIRMADO, IGUAL, "false")).isFalse();
    }

    @Test
    void camposDerivadosDoPedidoEDoCliente() {
        assertThat(avalia(PEDIDO_MES, IGUAL, "12")).isTrue();
        assertThat(avalia(CLIENTE_MES_ANIVERSARIO, IGUAL, "12")).isTrue();
        assertThat(avalia(CLIENTE_PEDIDOS_ANTERIORES, IGUAL, "0")).isTrue();
        assertThat(avalia(PEDIDO_SERVICO_ENTREGA, IGUAL, "1")).isTrue();
        assertThat(avalia(PRODUTO_PRECO, IGUAL, "40")).isTrue();
    }

    @Test
    void campoSemValorNuncaSatisfazARegra() {
        assertThat(avalia(PRODUTO_PRECO_ORIGINAL, MENOR, "100")).isFalse();
        assertThat(avalia(PRODUTO_PRECO_ORIGINAL, DIFERENTE, "100")).isFalse();
        assertThat(avalia(PRODUTO_PRECO_ORIGINAL, FORA_DA_LISTA, "100")).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"'30.00', '40.00', true", "'40.00', '40.00', false", "'45.00', '40.00', false", "'30.00', , false"})
    void produtoEmPromocaoQuandoOPrecoFicaAbaixoDoOriginal(String preco, String precoOriginal, boolean esperado) {
        ItemProdutoPedido item = item(produto(1L, CategoriaEnum.ACAO, CondicaoEnum.NOVO, "Oda", preco, precoOriginal), 1);

        assertThat(regra(PRODUTO_EM_PROMOCAO, IGUAL, "true").avaliar(CupomFixture.contexto(item).build(), item))
                .isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"1990-12-03, true", "1990-11-30, false", "1990-12-31, true"})
    void aniversarianteDoMesComparaComOMesDoPedido(LocalDate nascimento, boolean esperado) {
        ContextoCupom contexto = CupomFixture.contexto(ITEM).dataPedido(LocalDate.of(2026, 12, 16))
                .dataNascimentoCliente(nascimento).build();

        assertThat(regra(CLIENTE_ANIVERSARIANTE_DO_MES, IGUAL, "true").avaliar(contexto, null)).isEqualTo(esperado);
    }

    @Test
    void clienteSemDataDeNascimentoNaoEAniversariante() {
        ContextoCupom contexto = CupomFixture.contexto(ITEM).dataNascimentoCliente(null).build();

        assertThat(regra(CLIENTE_ANIVERSARIANTE_DO_MES, IGUAL, "false").avaliar(contexto, null)).isTrue();
    }

    @Test
    void numeroDoValorFixoEComparadoPeloValor() {
        assertThat(ContextoCupom.totalDoItem(ITEM)).isEqualByComparingTo(new BigDecimal("80"));
    }
}
