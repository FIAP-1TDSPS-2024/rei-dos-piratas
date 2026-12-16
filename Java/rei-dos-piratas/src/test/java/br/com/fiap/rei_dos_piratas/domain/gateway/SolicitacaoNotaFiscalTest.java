package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SolicitacaoNotaFiscalTest {

    private static final RegraNotaFiscal REGRA = new RegraNotaFiscal(0, 2);

    private InformacaoFiscal perfilLivro() {
        return new InformacaoFiscal(1L, "Mangá", null,
                new Ncm(49019900L, "Outros livros", null),
                new OrigemMercadoria(0L, "Nacional", null),
                new Cfop(5102L, "Venda no estado", null),
                new Cfop(6108L, "Venda a não contribuinte de outro estado", null),
                new Csosn(300L, "Imune", null),
                new UnidadeComercial(1L, "UN", "Unidade", null),
                new CstPisCofins(7L, "Isenta", null),
                new CstPisCofins(7L, "Isenta", null),
                null);
    }

    private Pedido pedido(String ufEntrega, InformacaoFiscal perfil) {
        Cliente cliente = new Cliente();
        cliente.setNomeCompleto("João Silva");
        cliente.setCpf("52998224725");

        Endereco endereco = new Endereco();
        endereco.setLogradouro("Avenida Paulista");
        endereco.setNumero(123);
        endereco.setBairro("Bela Vista");
        endereco.setCep("01310100");
        endereco.setCidade(new Cidade(1L, "São Paulo", new Estado(1L, "São Paulo", ufEntrega), "3550308"));

        Produto produto = new Produto(7L);
        produto.setNome("One Piece vol. 1");
        produto.setPreco(new BigDecimal("39.90"));
        produto.setInformacaoFiscal(perfil);

        Pedido pedido = new Pedido(cliente, endereco, List.of(new ItemProdutoPedido(produto, 2)), 1L, TipoPagamentoEnum.PIX);
        pedido.setId(10L);
        pedido.setValorFrete(new BigDecimal("15.50"));
        return pedido;
    }

    private SolicitacaoNotaFiscal venda(Pedido pedido) {
        return SolicitacaoNotaFiscal.venda(pedido, NotaFiscal.venda(pedido.getId()), "SP", REGRA);
    }

    @Test
    void usaAChaveDeIdempotenciaDaNota() {
        SolicitacaoNotaFiscal solicitacao = venda(pedido("SP", perfilLivro()));

        assertThat(solicitacao.chaveIdempotencia()).isEqualTo("nfe-pedido-10");
        assertThat(solicitacao.devolucao()).isFalse();
        assertThat(solicitacao.chaveAcessoReferenciada()).isNull();
    }

    @Test
    void itemLevaOsCodigosDoPerfilFiscalFormatados() {
        ItemNotaFiscal item = venda(pedido("SP", perfilLivro())).itens().get(0);

        assertThat(item.descricao()).isEqualTo("One Piece vol. 1");
        assertThat(item.ncm()).isEqualTo("49019900");
        assertThat(item.csosn()).isEqualTo("300");
        assertThat(item.cstPis()).isEqualTo("07");
        assertThat(item.cstCofins()).isEqualTo("07");
        assertThat(item.origem()).isZero();
        assertThat(item.unidade()).isEqualTo("UN");
        assertThat(item.cest()).isNull();
        assertThat(item.quantidade()).isEqualTo(2);
        assertThat(item.precoUnitario()).isEqualByComparingTo("39.90");
    }

    @Test
    void entregaNoEstadoDaLojaUsaOCfopEstadual() {
        assertThat(venda(pedido("SP", perfilLivro())).itens().get(0).cfop()).isEqualTo("5102");
    }

    @Test
    void entregaEmOutroEstadoUsaOCfopInterestadual() {
        assertThat(venda(pedido("RJ", perfilLivro())).itens().get(0).cfop()).isEqualTo("6108");
    }

    @Test
    void cestDoPerfilVaiNoItem() {
        InformacaoFiscal perfil = perfilLivro();
        perfil.setCest(new Cest(2803800L, "Livros", null));

        assertThat(venda(pedido("SP", perfil)).itens().get(0).cest()).isEqualTo("2803800");
    }

    @Test
    void destinatarioVemDoClienteEDoEnderecoDeEntrega() {
        DestinatarioNotaFiscal destinatario = venda(pedido("SP", perfilLivro())).destinatario();

        assertThat(destinatario.documento()).isEqualTo("52998224725");
        assertThat(destinatario.nome()).isEqualTo("João Silva");
        assertThat(destinatario.logradouro()).isEqualTo("Avenida Paulista");
        assertThat(destinatario.numero()).isEqualTo("123");
        assertThat(destinatario.bairro()).isEqualTo("Bela Vista");
        assertThat(destinatario.codigoMunicipio()).isEqualTo("3550308");
        assertThat(destinatario.municipio()).isEqualTo("São Paulo");
        assertThat(destinatario.uf()).isEqualTo("SP");
        assertThat(destinatario.cep()).isEqualTo("01310100");
    }

    @Test
    void levaFreteFormaDePagamentoEIndicadoresDaRegra() {
        SolicitacaoNotaFiscal solicitacao = venda(pedido("SP", perfilLivro()));

        assertThat(solicitacao.valorFrete()).isEqualByComparingTo("15.50");
        assertThat(solicitacao.formaPagamento()).isEqualTo(TipoPagamentoEnum.PIX);
        assertThat(solicitacao.modalidadeFrete()).isZero();
        assertThat(solicitacao.indicadorPresenca()).isEqualTo(2);
    }

    @Test
    void itemSemCupomVaiSemDesconto() {
        SolicitacaoNotaFiscal solicitacao = venda(pedido("SP", perfilLivro()));

        assertThat(solicitacao.itens().getFirst().desconto()).isEqualByComparingTo("0");
    }

    @Test
    void descontoDoCupomNosItensVaiEmCadaItem() {
        Pedido pedido = pedido("SP", perfilLivro());
        pedido.aplicarCupom(3L, "NATAL", new br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom(
                List.of(new BigDecimal("7.98")), BigDecimal.ZERO));

        SolicitacaoNotaFiscal solicitacao = venda(pedido);

        assertThat(solicitacao.itens().getFirst().precoUnitario()).isEqualByComparingTo("39.90");
        assertThat(solicitacao.itens().getFirst().desconto()).isEqualByComparingTo("7.98");
        assertThat(solicitacao.valorFrete()).isEqualByComparingTo("15.50");
    }

    @Test
    void descontoDoCupomNoFreteVaiComoFreteLiquido() {
        // Provisório (D-07 em decisoes-do-contador.md): frete líquido em vez de desconto no frete
        Pedido pedido = pedido("SP", perfilLivro());
        pedido.aplicarCupom(3L, "FRETE", new br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom(
                List.of(BigDecimal.ZERO), new BigDecimal("5.50")));

        SolicitacaoNotaFiscal solicitacao = venda(pedido);

        assertThat(solicitacao.valorFrete()).isEqualByComparingTo("10.00");
        assertThat(solicitacao.itens().getFirst().desconto()).isEqualByComparingTo("0");
    }

    @Test
    void produtoSemPerfilFiscalImpedeAEmissao() {
        Pedido pedido = pedido("SP", null);

        assertThatThrownBy(() -> venda(pedido))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("7");
    }
}
