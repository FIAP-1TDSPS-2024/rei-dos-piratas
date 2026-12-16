package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Endereco;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.RegraNotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Nota a emitir, sem formato de fornecedor. Os códigos fiscais e indicadores vêm do nosso sistema
 * (perfil fiscal e decisões do contador); campo nulo não é enviado e o emissor usa o padrão dele.
 *
 * @param chaveAcessoReferenciada só na devolução: chave da nota de venda original
 * @param formaPagamento ignorada na devolução, que vai sempre sem pagamento
 */
public record SolicitacaoNotaFiscal(
        String chaveIdempotencia,
        boolean devolucao,
        String chaveAcessoReferenciada,
        DestinatarioNotaFiscal destinatario,
        List<ItemNotaFiscal> itens,
        BigDecimal valorFrete,
        TipoPagamentoEnum formaPagamento,
        Integer modalidadeFrete,
        Integer indicadorConsumidorFinal,
        Integer indicadorPresenca,
        String informacoesComplementares,
        VolumeNotaFiscal volumes
) {

    /**
     * Nota de venda do pedido. O CFOP de cada item sai do perfil fiscal do produto: estadual quando a entrega
     * é na UF da loja, interestadual nos outros casos.
     */
    public static SolicitacaoNotaFiscal venda(Pedido pedido, NotaFiscal nota, String ufLoja, RegraNotaFiscal regra) {
        Endereco entrega = pedido.getEnderecoEntrega();
        String ufEntrega = entrega.getCidade().getEstado().getSigla();
        boolean mesmoEstado = ufEntrega != null && ufEntrega.equalsIgnoreCase(ufLoja);

        DestinatarioNotaFiscal destinatario = new DestinatarioNotaFiscal(
                pedido.getCliente().getCpf(),
                pedido.getCliente().getNomeCompleto(),
                entrega.getLogradouro(),
                String.valueOf(entrega.getNumero()),
                null,
                entrega.getBairro(),
                entrega.getCidade().getCodigoIbge(),
                entrega.getCidade().getNome(),
                ufEntrega,
                entrega.getCep());

        List<ItemNotaFiscal> itens = pedido.getProdutosAdicionados().stream()
                .map(item -> item(item, mesmoEstado))
                .toList();

        return new SolicitacaoNotaFiscal(
                nota.getChaveIdempotencia(),
                false,
                null,
                destinatario,
                itens,
                // Provisório (D-07): desconto do cupom de frete vai como frete líquido, até a decisão do contador
                pedido.freteCobrado(),
                pedido.getTipoPagamento(),
                regra.modalidadeFrete(),
                null,
                regra.indicadorPresenca(),
                null,
                null);
    }

    private static ItemNotaFiscal item(ItemProdutoPedido item, boolean mesmoEstado) {
        InformacaoFiscal perfil = item.getProduto().getInformacaoFiscal();
        if (perfil == null) {
            throw new RegraDeNegocioException(
                    "O produto ID=" + item.getProduto().getId() + " não tem informação fiscal para a nota.");
        }
        return new ItemNotaFiscal(
                item.getProduto().getNome(),
                perfil.getNcm().codigo(),
                (mesmoEstado ? perfil.getCfopEstadual() : perfil.getCfopInterestadual()).codigo(),
                perfil.getUnidade().sigla(),
                perfil.getCsosn().codigo(),
                perfil.getCstPis().codigo(),
                perfil.getCstCofins().codigo(),
                perfil.getOrigem().id().intValue(),
                perfil.getCest() == null ? null : perfil.getCest().codigo(),
                item.getQuantidade(),
                item.getPrecoUnitario(),
                item.getValorDesconto());
    }
}
