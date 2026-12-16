package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.BoletoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.EstornoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.PixQrCodeOutDto;

import java.util.List;
import java.util.Map;

public interface PedidoController {
    Page<PedidoOutDto> findAllByCliente(int pageNumber, int pageSize);
    Page<PedidoOutDto> findAllByStatus(int pageNumber, int pageSize, StatusEnum status);
    PedidoOutDto findById(Long id);
    /** {@code ipRemoto}: IP do comprador, exigido pelo Asaas nos pagamentos com cartão. */
    PedidoOutDto fazerPedido(PedidoInDto pedido, String ipRemoto);

    /** Prévia de frete, desconto do cupom e total do pedido do cliente logado, sem criar nada. */
    br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SimulacaoPedidoOutDto simularPedido(PedidoInDto pedido);
    String organizarPedidosParaEnvio(List<Long> pedidos);
    Map<Long, String> gerarEtiquetasParaEnvio(List<Long> pedidos);
    String imprimirEtiquetasEnvio(List<Long> pedidos);
    PedidoOutDto cancelarPedido(Long id);
    PixQrCodeOutDto obterQrCodeCobrancaPix(Long id);
    BoletoOutDto obterBoleto(Long id);

    List<EstornoOutDto> listarEstornos(Long id);

    /** Nota fiscal de venda do pedido; nulo se ainda não foi solicitada. */
    br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto findNotaFiscal(Long id);

    /** PDF do DANFE da nota de venda (só o dono do pedido ou funcionário). */
    byte[] baixarDanfe(Long id);

    /** Pedidos cancelados com a nota de venda ainda autorizada. */
    List<PedidoOutDto> listarPedidosComNotaACancelar();

    /** Nova tentativa de cancelar a nota de um pedido cancelado; devolve a situação atualizada. */
    br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto cancelarNotaFiscal(Long id);

    /** Consulta a nota no emissor e devolve a situação atualizada. */
    br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto atualizarNotaFiscal(Long id);
}
