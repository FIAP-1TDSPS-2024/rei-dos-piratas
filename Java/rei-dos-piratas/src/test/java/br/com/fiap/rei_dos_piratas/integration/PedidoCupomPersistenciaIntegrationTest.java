package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Descontos de cupom gravados no pedido e nos itens (V61). */
@SpringBootTest
@Transactional
class PedidoCupomPersistenciaIntegrationTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T15:00:00Z");

    @Autowired EntityManager em;
    @Autowired PedidoRepository pedidos;
    @Autowired CupomRepository cupons;
    @Autowired ClienteRepository clientes;
    @Autowired EnderecoRepository enderecos;
    @Autowired ProdutoRepository produtos;

    void sql(String sql) { em.createNativeQuery(sql).executeUpdate(); }
    void sincronizar() { em.flush(); em.clear(); }

    @BeforeEach
    void preparar() {
        sql("INSERT INTO CARRINHOS (id) VALUES (9721)");
        sql("""
            INSERT INTO CLIENTES (id,user_name,nome_completo,email,senha,usuario_ativo,data_cadastro,
                perfil_id,data_nascimento,sexo,cpf,celular,carrinho_id)
            VALUES (9721,'cliente_cupom_pedido','Cliente Cupom','cupom-pedido@example.com','test',true,CURRENT_DATE,
                (SELECT id FROM PERFIS WHERE nome='CLIENT'),'1990-01-01','M','52998224725','11987654321',9721)
            """);
        sql("""
            INSERT INTO ENDERECO (id,numero,cep,logradouro,bairro,endereco_ativo,cidade_id,cliente_id)
            VALUES (9721,100,'01001000','Rua Cupom','Centro',true,(SELECT MIN(id) FROM CIDADES),9721)
            """);
        sql("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
            VALUES (9721,'Produto Cupom','Produto para testar cupons','Autor Teste',
                'AVENTURA','https://example.com/manga.jpg',100.00,100.00,10,20,14,2,0.30,'NOVO',1,(SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
            """);
        sincronizar();
    }

    private Cupom cupomGravado() {
        Cupom cupom = cupons.salvar(Cupom.builder().codigo("PEDIDO10").alvo(AlvoDescontoEnum.ITENS)
                .tipoDesconto(TipoDescontoEnum.PERCENTUAL).valor(BigDecimal.TEN)
                .validoDe(AGORA.minus(Duration.ofDays(1))).validoAte(AGORA.plus(Duration.ofDays(30)))
                .ativo(true).funcionarioId(1L).criadoEm(AGORA).build());
        sincronizar();
        return cupom;
    }

    private Pedido novoPedido() {
        Pedido pedido = new Pedido(clientes.findById(9721L), enderecos.findById(9721L),
                List.of(new ItemProdutoPedido(produtos.findById(9721L), 2)), 1L, TipoPagamentoEnum.PIX);
        pedido.setValorFrete(new BigDecimal("21.19"));
        return pedido;
    }

    @Test
    void pedidoComCupomGravaERelerOsDescontosEOCodigo() {
        Cupom cupom = cupomGravado();
        Pedido pedido = novoPedido();
        pedido.aplicarCupom(cupom.getId(), cupom.getCodigo(),
                new AplicacaoCupom(List.of(new BigDecimal("20.00")), new BigDecimal("5.00")));
        pedido.setValorTotal(pedido.calcularValorTotal());
        pedido.getPagamento().setValor(pedido.getValorTotal());

        Long id = pedidos.create(pedido).getId();
        sincronizar();
        Pedido relido = pedidos.findById(id);

        assertThat(relido.getCupomId()).isEqualTo(cupom.getId());
        assertThat(relido.getCodigoCupom()).isEqualTo("PEDIDO10");
        assertThat(relido.getDescontoItens()).isEqualByComparingTo("20.00");
        assertThat(relido.getDescontoFrete()).isEqualByComparingTo("5.00");
        assertThat(relido.getProdutosAdicionados().get(0).getValorDesconto()).isEqualByComparingTo("20.00");
        assertThat(relido.getValorTotal()).isEqualByComparingTo("196.19");
    }

    @Test
    void pedidoSemCupomRelerDescontosZerados() {
        Pedido pedido = novoPedido();
        pedido.setValorTotal(pedido.calcularValorTotal());
        pedido.getPagamento().setValor(pedido.getValorTotal());

        Long id = pedidos.create(pedido).getId();
        sincronizar();
        Pedido relido = pedidos.findById(id);

        assertThat(relido.getCupomId()).isNull();
        assertThat(relido.getCodigoCupom()).isNull();
        assertThat(relido.getDescontoItens()).isEqualByComparingTo("0");
        assertThat(relido.getDescontoFrete()).isEqualByComparingTo("0");
        assertThat(relido.getProdutosAdicionados().get(0).getValorDesconto()).isEqualByComparingTo("0");
    }

    @Test
    void atualizarOPedidoMantemOsDescontos() {
        Cupom cupom = cupomGravado();
        Pedido pedido = novoPedido();
        pedido.aplicarCupom(cupom.getId(), cupom.getCodigo(), new AplicacaoCupom(List.of(new BigDecimal("20.00")), BigDecimal.ZERO));
        pedido.setValorTotal(pedido.calcularValorTotal());
        pedido.getPagamento().setValor(pedido.getValorTotal());
        Long id = pedidos.create(pedido).getId();
        sincronizar();

        Pedido relido = pedidos.findById(id);
        relido.setStatusEnvio("teste");
        pedidos.update(relido);
        sincronizar();

        assertThat(pedidos.findById(id).getDescontoItens()).isEqualByComparingTo("20.00");
        assertThat(pedidos.findById(id).getProdutosAdicionados().get(0).getValorDesconto()).isEqualByComparingTo("20.00");
    }

    @Test
    void contaSoOsPedidosNaoCanceladosDoCliente() {
        assertThat(pedidos.contarPedidosNaoCancelados(9721L)).isZero();
        Long ativo = pedidos.create(comTotal(novoPedido())).getId();
        Long cancelado = pedidos.create(comTotal(novoPedido())).getId();
        sql("UPDATE PEDIDOS SET status = 'CANCELADO' WHERE id = " + cancelado);
        sincronizar();

        assertThat(ativo).isNotNull();
        assertThat(pedidos.contarPedidosNaoCancelados(9721L)).isEqualTo(1);
        assertThat(pedidos.contarPedidosNaoCancelados(-1L)).isZero();
    }

    @Test
    void bancoRecusaDescontoNegativo() {
        Long id = pedidos.create(comTotal(novoPedido())).getId();
        sincronizar();

        assertThatThrownBy(() -> {
            sql("UPDATE PEDIDOS SET desconto_itens = -1 WHERE id = " + id);
            em.flush();
        }).isInstanceOfAny(PersistenceException.class, DataIntegrityViolationException.class);
    }

    private static Pedido comTotal(Pedido pedido) {
        pedido.setValorTotal(pedido.calcularValorTotal());
        pedido.getPagamento().setValor(pedido.getValorTotal());
        return pedido;
    }
}
