package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.repository.*;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Persistência da NotaFiscal: nota de venda no Pedido e nota de devolução na Devolucao, ligada à original. */
@SpringBootTest
@Transactional
class NotaFiscalPersistenciaIntegrationTest {

    private static final String CHAVE_ACESSO = "35260545920661000173550040000008201880873311";
    private static final LocalDateTime AUTORIZADA_EM = LocalDateTime.of(2026, 11, 20, 10, 30);

    @Autowired EntityManager em;
    @Autowired PedidoRepository pedidos;
    @Autowired DevolucaoRepository devolucoes;
    @Autowired ClienteRepository clientes;
    @Autowired EnderecoRepository enderecos;
    @Autowired ProdutoRepository produtos;

    void sql(String sql) { em.createNativeQuery(sql).executeUpdate(); }
    void sincronizar() { em.flush(); em.clear(); }

    @BeforeEach
    void preparar() {
        sql("INSERT INTO CARRINHOS (id) VALUES (9801)");
        sql("""
            INSERT INTO CLIENTES (id,user_name,nome_completo,email,senha,usuario_ativo,data_cadastro,
                perfil_id,data_nascimento,sexo,cpf,celular,carrinho_id)
            VALUES (9801,'cliente_nota','Cliente Nota','nota@example.com','test',true,CURRENT_DATE,
                (SELECT id FROM PERFIS WHERE nome='CLIENT'),'1990-01-01','M','52998224725','11987654321',9801)
            """);
        sql("""
            INSERT INTO ENDERECO (id,numero,cep,logradouro,bairro,endereco_ativo,cidade_id,cliente_id)
            VALUES (9801,100,'01001000','Rua Nota','Centro',true,(SELECT MIN(id) FROM CIDADES),9801)
            """);
        sql("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
            VALUES (9801,'Produto Nota','Produto para testar notas fiscais','Autor Teste',
                'AVENTURA','https://example.com/manga.jpg',100.00,100.00,10,20,14,2,0.30,'NOVO',1,
                (SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
            """);
        sincronizar();
    }

    private Pedido pedidoGravado() {
        Pedido pedido = new Pedido(clientes.findById(9801L), enderecos.findById(9801L),
                List.of(new ItemProdutoPedido(produtos.findById(9801L), 2)), 1L, TipoPagamentoEnum.PIX);
        pedido.setValorFrete(new BigDecimal("21.19"));
        pedido.setValorTotal(new BigDecimal("221.19"));
        pedido.getPagamento().setValor(pedido.getValorTotal());
        Pedido criado = pedidos.create(pedido);
        sincronizar();
        return criado;
    }

    /** Pedido com a nota de venda já autorizada, relido do banco. */
    private Pedido pedidoComNotaAutorizada() {
        Pedido pedido = pedidos.findById(pedidoGravado().getId());
        NotaFiscal venda = NotaFiscal.venda(pedido.getId());
        venda.setIdDocumento("nf_venda_" + pedido.getId());
        venda.setStatus(StatusNotaFiscalEnum.AUTORIZADA);
        venda.setNumero(820);
        venda.setSerie(4);
        venda.setChaveAcesso(CHAVE_ACESSO);
        venda.setProtocolo("135260000000001");
        venda.setChaveXml("notas/" + pedido.getId() + "/nfe.xml");
        venda.setDataAutorizacao(AUTORIZADA_EM);
        pedido.setNotaFiscal(venda);
        pedidos.update(pedido);
        sincronizar();
        return pedidos.findById(pedido.getId());
    }

    private Long devolucaoGravada(Long pedidoId) {
        em.createNativeQuery("""
                INSERT INTO DEVOLUCOES (pedido_id,motivo,motivo_devolucao_id,data_solicitacao,status)
                VALUES (:pedido,'ARREPENDIMENTO',(SELECT id FROM MOTIVOS_DEVOLUCAO WHERE codigo='ARREPENDIMENTO'),
                    CURRENT_DATE,'RETORNADO')
                """).setParameter("pedido", pedidoId).executeUpdate();
        return ((Number) em.createNativeQuery("SELECT MAX(id) FROM DEVOLUCOES WHERE pedido_id = :pedido")
                .setParameter("pedido", pedidoId).getSingleResult()).longValue();
    }

    @Test
    void pedidoSemNotaFiscalContinuaSendoLido() {
        Pedido pedido = pedidos.findById(pedidoGravado().getId());

        assertThat(pedido.getNotaFiscal()).isNull();
    }

    @Test
    void notaDeVendaEhGravadaERelidaComOPedido() {
        NotaFiscal nota = pedidoComNotaAutorizada().getNotaFiscal();

        assertThat(nota.getId()).isNotNull();
        assertThat(nota.isDevolucao()).isFalse();
        assertThat(nota.getNotaOriginal()).isNull();
        assertThat(nota.getChaveIdempotencia()).startsWith("nfe-pedido-");
        assertThat(nota.getStatus()).isEqualTo(StatusNotaFiscalEnum.AUTORIZADA);
        assertThat(nota.getNumero()).isEqualTo(820);
        assertThat(nota.getSerie()).isEqualTo(4);
        assertThat(nota.getChaveAcesso()).isEqualTo(CHAVE_ACESSO);
        assertThat(nota.getProtocolo()).isEqualTo("135260000000001");
        assertThat(nota.getChaveXml()).endsWith("/nfe.xml");
        assertThat(nota.getDataSolicitacao()).isNotNull();
        assertThat(nota.getDataAutorizacao()).isEqualTo(AUTORIZADA_EM);
    }

    @Test
    void notaDeVendaAtualizadaNaoDuplicaALinha() {
        Pedido pedido = pedidoComNotaAutorizada();
        pedido.getNotaFiscal().setStatus(StatusNotaFiscalEnum.CANCELADA);

        pedidos.update(pedido);
        sincronizar();

        Number total = (Number) em.createNativeQuery("SELECT COUNT(*) FROM NOTAS_FISCAIS WHERE pedido_id = :p")
                .setParameter("p", pedido.getId()).getSingleResult();
        assertThat(total.longValue()).isEqualTo(1);
        assertThat(pedidos.findById(pedido.getId()).getNotaFiscal().getStatus()).isEqualTo(StatusNotaFiscalEnum.CANCELADA);
    }

    @Test
    void notaDeDevolucaoEhGravadaLigadaANotaOriginal() {
        Pedido pedido = pedidoComNotaAutorizada();
        Long devolucaoId = devolucaoGravada(pedido.getId());
        sincronizar();
        Devolucao devolucao = devolucoes.findById(devolucaoId);
        devolucao.setNotaFiscal(NotaFiscal.devolucao(pedido.getNotaFiscal(), devolucaoId));

        devolucoes.update(devolucao);
        sincronizar();
        NotaFiscal relida = devolucoes.findById(devolucaoId).getNotaFiscal();

        assertThat(relida.getId()).isNotNull();
        assertThat(relida.isDevolucao()).isTrue();
        assertThat(relida.getChaveIdempotencia()).isEqualTo("nfe-devolucao-" + devolucaoId);
        assertThat(relida.getNotaOriginal().getId()).isEqualTo(pedido.getNotaFiscal().getId());
        assertThat(relida.getNotaOriginal().getChaveAcesso()).isEqualTo(CHAVE_ACESSO);
        assertThat(pedidos.findById(pedido.getId()).getNotaFiscal().isDevolucao()).isFalse();
    }

    @Test
    void bancoRecusaNotaDeDevolucaoSemNotaOriginal() {
        Pedido pedido = pedidoGravado();
        Long devolucaoId = devolucaoGravada(pedido.getId());

        assertThatThrownBy(() -> sql("""
                INSERT INTO NOTAS_FISCAIS (devolucao_id, devolucao, chave_idempotencia, status, data_solicitacao)
                VALUES (%d, TRUE, 'nfe-devolucao-sem-original', 'SOLICITADA', CURRENT_TIMESTAMP)
                """.formatted(devolucaoId)))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void bancoRecusaChaveDeIdempotenciaRepetida() {
        Pedido primeiro = pedidoGravado();
        Pedido segundo = pedidoGravado();

        sql("INSERT INTO NOTAS_FISCAIS (pedido_id, devolucao, chave_idempotencia, status, data_solicitacao) "
                + "VALUES (" + primeiro.getId() + ", FALSE, 'nfe-repetida', 'SOLICITADA', CURRENT_TIMESTAMP)");

        assertThatThrownBy(() -> sql("INSERT INTO NOTAS_FISCAIS (pedido_id, devolucao, chave_idempotencia, status, data_solicitacao) "
                + "VALUES (" + segundo.getId() + ", FALSE, 'nfe-repetida', 'SOLICITADA', CURRENT_TIMESTAMP)"))
                .isInstanceOf(RuntimeException.class);
    }
}
