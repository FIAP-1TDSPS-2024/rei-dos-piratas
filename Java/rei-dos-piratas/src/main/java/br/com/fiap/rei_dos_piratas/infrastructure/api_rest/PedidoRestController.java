package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.controller.PedidoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;
import br.com.fiap.rei_dos_piratas.infrastructure.web.IpDoComprador;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.BoletoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.EstornoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.PixQrCodeOutDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Pedidos", description = "Operações para criação e atualização de pedidos")
@RestController
@RequestMapping("/pedidos")
public class PedidoRestController {

    private final PedidoController controller;

    public PedidoRestController(PedidoController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Listar pedidos do cliente", description = "Retorna pedidos do cliente paginados")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista retornada"),
            @ApiResponse(responseCode = "204", description = "Nenhum pedido encontrado")
    })
    @GetMapping()
    public ResponseEntity<Page<PedidoOutDto>> findAllByCliente(
            @RequestParam(name = "pageSize", required = false, defaultValue = "10") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber) {

        Page<PedidoOutDto> pagePedidos = this.controller.findAllByCliente(pageNumber, pageSize);

        return ResponseEntity.ok(pagePedidos);
    }

    @Operation(summary = "Listar pedidos por status (funcionários)", description = "Retorna pedidos filtrados por status, com paginação — exclusivo para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista retornada"),
            @ApiResponse(responseCode = "204", description = "Nenhum pedido encontrado")
    })
    @GetMapping("/status/{status}")
    public ResponseEntity<Page<PedidoOutDto>> findAllByStatus(
            @PathVariable("status") StatusEnum status,
            @RequestParam(name = "pageSize", required = false, defaultValue = "10") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber) {

        Page<PedidoOutDto> pagePedidos = this.controller.findAllByStatus(pageNumber, pageSize, status);
        return ResponseEntity.ok(pagePedidos);
    }

    @Operation(summary = "Buscar pedido por id", description = "Retorna um pedido pelo id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido encontrado"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<PedidoOutDto> findById(@PathVariable("id") Long id) {
        PedidoOutDto pedido = this.controller.findById(id);
        return ResponseEntity.ok(pedido);
    }

    @Operation(summary = "Gerar QR Code Pix do pedido", description = "Retorna o QR Code Pix e o código copia e cola da cobrança do pedido")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "QR Code gerado"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado"),
            @ApiResponse(responseCode = "400", description = "Pedido não está aguardando pagamento")
    })
    @GetMapping("/{id}/pix-qrcode")
    public ResponseEntity<PixQrCodeOutDto> obterQrCodePix(@PathVariable("id") Long id) {
        return ResponseEntity.ok(this.controller.obterQrCodeCobrancaPix(id));
    }

    @Operation(summary = "Consultar boleto do pedido", description = "Retorna linha digitável, código de barras, URL do PDF e vencimento do boleto do pedido (só o dono do pedido ou funcionário)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Boleto retornado"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado"),
            @ApiResponse(responseCode = "400", description = "Pedido não foi pago com boleto ou não tem cobrança")
    })
    @GetMapping("/{id}/boleto")
    public ResponseEntity<BoletoOutDto> obterBoleto(@PathVariable("id") Long id) {
        return ResponseEntity.ok(this.controller.obterBoleto(id));
    }

    @Operation(summary = "Baixar o DANFE da nota fiscal", description = "PDF (A4) da NF-e de venda do pedido, depois da autorização (só o dono do pedido ou funcionário)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF do DANFE"),
            @ApiResponse(responseCode = "400", description = "Nota fiscal ainda não autorizada"),
            @ApiResponse(responseCode = "404", description = "Pedido ou nota fiscal não encontrados"),
            @ApiResponse(responseCode = "502", description = "Emissor de nota fiscal indisponível")
    })
    @GetMapping("/{id}/nota-fiscal/danfe")
    public ResponseEntity<byte[]> baixarDanfe(@PathVariable("id") Long id) {
        return DanfeResposta.pdf(id, this.controller.baixarDanfe(id));
    }

    @Operation(summary = "Consultar estornos do pedido", description = "Lista os estornos do pagamento do pedido, com o link de dados bancários no estorno de boleto (só o dono do pedido ou funcionário)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estornos retornados (lista vazia se não houver)"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado")
    })
    @GetMapping("/{id}/estornos")
    public ResponseEntity<List<EstornoOutDto>> listarEstornos(@PathVariable("id") Long id) {
        return ResponseEntity.ok(this.controller.listarEstornos(id));
    }

    @Operation(summary = "Simular pedido",
            description = "Calcula frete, desconto do cupom (codigo_cupom, opcional) e total como na criação do pedido, "
                    + "sem criar o pedido, sem baixar estoque e sem reservar o cupom")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Valores calculados"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, serviço de frete inexistente ou cupom que não se aplica")
    })
    @PostMapping("/simulacao")
    public ResponseEntity<br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SimulacaoPedidoOutDto> simularPedido(
            @Valid @RequestBody PedidoInDto pedido) {
        return ResponseEntity.ok(this.controller.simularPedido(pedido));
    }

    @Operation(summary = "Fazer pedido", description = "Finaliza itens e cria um novo pedido")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido criado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos")
    })
    @PostMapping()
    public ResponseEntity<PedidoOutDto> fazerPedido(@Valid @RequestBody PedidoInDto pedido, HttpServletRequest request) {
        PedidoOutDto novoPedido = this.controller.fazerPedido(pedido, IpDoComprador.de(request));
        return ResponseEntity.ok(novoPedido);
    }

    @Operation(summary = "Organizar pedidos para entrega", description = "Organiza pedidos para entrega e atualiza status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedidos organizados"),
            @ApiResponse(responseCode = "400", description = "Erro na organização de pedidos")
    })
    @PutMapping("/organizar-pedidos")
    public ResponseEntity<String> organizarPedidosParaEnvio(@RequestBody List<Long> pedidos){
        String message = this.controller.organizarPedidosParaEnvio(pedidos);
        if (message != null){
            return ResponseEntity.badRequest().body(message);
        }
        else {
            return ResponseEntity.ok().build();
        }
    }

    @Operation(summary = "Gerar etiquetas de pedidos", description = "Gerar etiquetas de pedidos para entrega e atualiza status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Etiquetas geradas"),
            @ApiResponse(responseCode = "400", description = "Erro na geração de etiquetas")
    })
    @PutMapping("/gerar-etiquetas")
    public ResponseEntity<Map<Long, String>> gerarEtiquetasParaEnvio(@RequestBody List<Long> pedidos){
        Map<Long, String> result = this.controller.gerarEtiquetasParaEnvio(pedidos);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Imprimir etiquetas de pedidos", description = "Imprimir etiquetas de pedidos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedidos impressos"),
            @ApiResponse(responseCode = "400", description = "Erro na impressão de pedidos")
    })
    @PutMapping("/imprimir-etiquetas")
    public ResponseEntity<String> imprimirEtiquetasParaEnvio(@RequestBody List<Long> pedidos){
        String linkImpressao = this.controller.imprimirEtiquetasEnvio(pedidos);
        return ResponseEntity.ok(linkImpressao);
    }


    @Operation(summary = "Cancelar pedido", description = "Cancela o pedido informado")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido cancelado"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado")
    })
    @PutMapping("/cancelamento/{id}")
    public ResponseEntity<PedidoOutDto> cancelarPedido(@PathVariable Long id){
        PedidoOutDto pedido = this.controller.cancelarPedido(id);
        return ResponseEntity.ok(pedido);
    }
}
