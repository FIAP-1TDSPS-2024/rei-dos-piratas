package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.EnderecoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Consulta dos pedidos de cartão que ficaram sem cobrança (sem resposta do Asaas na criação). */
@SpringBootTest
@Transactional
class PedidoExpiracaoPersistenciaIntegrationTest {

    private static final LocalDateTime LIMITE = LocalDateTime.of(2026, 12, 21, 12, 0);

    @Autowired EntityManager em;
    @Autowired PedidoRepository pedidos;
    @Autowired ClienteRepository clientes;
    @Autowired EnderecoRepository enderecos;
    @Autowired ProdutoRepository produtos;

    void sql(String sql) { em.createNativeQuery(sql).executeUpdate(); }
    void sincronizar() { em.flush(); em.clear(); }

    @BeforeEach
    void preparar() {
        sql("INSERT INTO CARRINHOS (id) VALUES (9731)");
        sql("""
            INSERT INTO CLIENTES (id,user_name,nome_completo,email,senha,usuario_ativo,data_cadastro,
                perfil_id,data_nascimento,sexo,cpf,celular,carrinho_id)
            VALUES (9731,'cliente_expiracao','Cliente Expiracao','expiracao@example.com','test',true,CURRENT_DATE,
                (SELECT id FROM PERFIS WHERE nome='CLIENT'),'1990-01-01','M','52998224725','11987654321',9731)
            """);
        sql("""
            INSERT INTO ENDERECO (id,numero,cep,logradouro,bairro,endereco_ativo,cidade_id,cliente_id)
            VALUES (9731,100,'01001000','Rua Expiracao','Centro',true,(SELECT MIN(id) FROM CIDADES),9731)
            """);
        sql("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
            VALUES (9731,'Produto Expiracao','Produto para testar expiracao','Autor Teste',
                'AVENTURA','https://example.com/manga.jpg',100.00,100.00,10,20,14,2,0.30,'NOVO',1,(SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
            """);
        sincronizar();
    }

    /** Pedido gravado com o pagamento criado em {@code criadoEm} e a cobrança informada (ou nenhuma). */
    private Long pedido(TipoPagamentoEnum tipo, LocalDateTime criadoEm, String idCobranca, String status) {
        Pedido pedido = new Pedido(clientes.findById(9731L), enderecos.findById(9731L),
                List.of(new ItemProdutoPedido(produtos.findById(9731L), 1)), 1L, tipo);
        pedido.setValorFrete(new BigDecimal("10.00"));
        pedido.setValorTotal(pedido.calcularValorTotal());
        pedido.getPagamento().setValor(pedido.getValorTotal());
        Long id = pedidos.create(pedido).getId();
        sql("UPDATE PAGAMENTOS SET data_criacao = TIMESTAMP '" + criadoEm.toString().replace('T', ' ') + "', id_cobranca = "
                + (idCobranca == null ? "NULL" : "'" + idCobranca + "'") + " WHERE pedido_id = " + id);
        sql("UPDATE PEDIDOS SET status = '" + status + "' WHERE id = " + id);
        sincronizar();
        return id;
    }

    @Test
    void trazQualquerTipoAguardandoPagamentoSemCobrancaCriadoAntesDoLimite() {
        Long preso = pedido(TipoPagamentoEnum.CREDIT_CARD, LIMITE.minusMinutes(1), null, "AGUARDANDO_PAGAMENTO");
        pedido(TipoPagamentoEnum.CREDIT_CARD, LIMITE.plusMinutes(1), null, "AGUARDANDO_PAGAMENTO");
        pedido(TipoPagamentoEnum.CREDIT_CARD, LIMITE.minusHours(2), "pay_9731_com", "AGUARDANDO_PAGAMENTO");
        pedido(TipoPagamentoEnum.CREDIT_CARD, LIMITE.minusHours(2), null, "CANCELADO");
        Long pix = pedido(TipoPagamentoEnum.PIX, LIMITE.minusHours(2), null, "AGUARDANDO_PAGAMENTO");
        Long boleto = pedido(TipoPagamentoEnum.BOLETO, LIMITE.minusHours(2), null, "AGUARDANDO_PAGAMENTO");
        pedido(TipoPagamentoEnum.PIX, LIMITE.minusHours(2), "pay_9731_pix", "AGUARDANDO_PAGAMENTO");

        assertThat(pedidos.findSemCobrancaCriadosAntes(LIMITE)).containsExactly(preso, pix, boleto);
    }

    @Test
    void semPedidosPresosDevolveListaVazia() {
        assertThat(pedidos.findSemCobrancaCriadosAntes(LIMITE)).isEmpty();
    }
}
