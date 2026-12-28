package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.EntidadeRegraCupom.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.TipoDadoRegraCupom.*;

/**
 * Campos que podem entrar numa regra de cupom. Cada um tem uma linha em CAMPOS_REGRA_CUPOM com o mesmo código
 * (a tabela guarda o rótulo exibido; a leitura do valor fica aqui).
 */
public enum CampoRegraCupom {
    PRODUTO_ID(PRODUTO, NUMERO, null),
    PRODUTO_CATEGORIA(PRODUTO, ENUM, CategoriaEnum.class),
    /** Qualquer gênero do produto, e não só o principal (PRODUTO_CATEGORIA). */
    PRODUTO_GENERO(PRODUTO, GENERO, null),
    PRODUTO_CONDICAO(PRODUTO, ENUM, CondicaoEnum.class),
    PRODUTO_AUTOR(PRODUTO, TEXTO, null),
    PRODUTO_PRECO(PRODUTO, NUMERO, null),
    PRODUTO_PRECO_ORIGINAL(PRODUTO, NUMERO, null),
    /** Preço original preenchido e maior que o preço cobrado. */
    PRODUTO_EM_PROMOCAO(PRODUTO, BOOLEANO, null),
    PEDIDO_SUBTOTAL(PEDIDO, NUMERO, null),
    PEDIDO_QUANTIDADE_ITENS(PEDIDO, NUMERO, null),
    PEDIDO_FORMA_PAGAMENTO(PEDIDO, ENUM, TipoPagamentoEnum.class),
    PEDIDO_UF_ENTREGA(PEDIDO, TEXTO, null),
    PEDIDO_SERVICO_ENTREGA(PEDIDO, NUMERO, null),
    PEDIDO_DATA(PEDIDO, DATA, null),
    PEDIDO_MES(PEDIDO, NUMERO, null),
    CLIENTE_DATA_CADASTRO(CLIENTE, DATA, null),
    CLIENTE_MES_ANIVERSARIO(CLIENTE, NUMERO, null),
    /** Mês do nascimento igual ao mês do pedido. */
    CLIENTE_ANIVERSARIANTE_DO_MES(CLIENTE, BOOLEANO, null),
    CLIENTE_PEDIDOS_ANTERIORES(CLIENTE, NUMERO, null),
    CLIENTE_EMAIL_CONFIRMADO(CLIENTE, BOOLEANO, null);

    private final EntidadeRegraCupom entidade;
    private final TipoDadoRegraCupom tipoDado;
    private final Class<? extends Enum<?>> tipoEnum;

    CampoRegraCupom(EntidadeRegraCupom entidade, TipoDadoRegraCupom tipoDado, Class<? extends Enum<?>> tipoEnum) {
        this.entidade = entidade;
        this.tipoDado = tipoDado;
        this.tipoEnum = tipoEnum;
    }

    public EntidadeRegraCupom entidade() {
        return entidade;
    }

    public TipoDadoRegraCupom tipoDado() {
        return tipoDado;
    }

    /** Enum dos valores, só para campos do tipo ENUM. */
    public Class<? extends Enum<?>> tipoEnum() {
        return tipoEnum;
    }

    /** Lê o valor do campo. {@code item} só é usado (e só é obrigatório) nos campos de produto. */
    public Object ler(ContextoCupom contexto, ItemProdutoPedido item) {
        return switch (this) {
            case PRODUTO_ID -> numero(item.getProduto().getId());
            case PRODUTO_CATEGORIA -> item.getProduto().getCategoria();
            case PRODUTO_GENERO -> generos(item.getProduto());
            case PRODUTO_CONDICAO -> item.getProduto().getCondicao();
            case PRODUTO_AUTOR -> item.getProduto().getAutor();
            case PRODUTO_PRECO -> item.getPrecoUnitario();
            case PRODUTO_PRECO_ORIGINAL -> item.getProduto().getPrecoOriginal();
            case PRODUTO_EM_PROMOCAO -> emPromocao(item);
            case PEDIDO_SUBTOTAL -> contexto.subtotal();
            case PEDIDO_QUANTIDADE_ITENS -> BigDecimal.valueOf(contexto.quantidadeItens());
            case PEDIDO_FORMA_PAGAMENTO -> contexto.formaPagamento();
            case PEDIDO_UF_ENTREGA -> contexto.ufEntrega();
            case PEDIDO_SERVICO_ENTREGA -> numero(contexto.servicoEntrega());
            case PEDIDO_DATA -> contexto.dataPedido();
            case PEDIDO_MES -> mes(contexto.dataPedido());
            case CLIENTE_DATA_CADASTRO -> contexto.dataCadastroCliente();
            case CLIENTE_MES_ANIVERSARIO -> mes(contexto.dataNascimentoCliente());
            case CLIENTE_ANIVERSARIANTE_DO_MES -> aniversariante(contexto);
            case CLIENTE_PEDIDOS_ANTERIORES -> BigDecimal.valueOf(contexto.pedidosAnterioresCliente());
            case CLIENTE_EMAIL_CONFIRMADO -> contexto.emailConfirmadoCliente();
        };
    }

    private static List<String> generos(Produto produto) {
        return produto.getGeneros() == null ? null : produto.getGeneros().stream().map(Genero::codigo).toList();
    }

    private static boolean emPromocao(ItemProdutoPedido item) {
        BigDecimal original = item.getProduto().getPrecoOriginal();
        return original != null && original.compareTo(item.getPrecoUnitario()) > 0;
    }

    private static boolean aniversariante(ContextoCupom contexto) {
        return contexto.dataNascimentoCliente() != null && contexto.dataPedido() != null
                && contexto.dataNascimentoCliente().getMonth() == contexto.dataPedido().getMonth();
    }

    private static BigDecimal numero(Long valor) {
        return valor == null ? null : BigDecimal.valueOf(valor);
    }

    private static BigDecimal mes(LocalDate data) {
        return data == null ? null : BigDecimal.valueOf(data.getMonthValue());
    }
}
