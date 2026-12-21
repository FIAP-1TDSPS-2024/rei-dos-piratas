package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.asaas;

import br.com.fiap.rei_dos_piratas.infrastructure.config.feign.CobrancaFeignConfig;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.asaas.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(contextId = "cobranca-app", name = "cobranca-api", configuration = CobrancaFeignConfig.class)
public interface CobrancaAppClient {

    @PostMapping("/v3/customers")
    ClienteCobrancaResponseDto criarNovoCliente(@RequestBody ClienteCobrancaRequestDto request);

    @PostMapping("/v3/payments/")
    PagamentoCobrancaResponseDto criarNovaCobranca(@RequestBody PagamentoCobrancaRequestDto request);

    @PostMapping("/v3/creditCard/tokenizeCreditCard")
    TokenizacaoCartaoResponseDto tokenizarCartao(@RequestBody TokenizacaoCartaoRequestDto request);

    @GetMapping("/v3/payments/{id}/pixQrCode")
    PixQrCodeResponseDto obterQrCodePix(@PathVariable("id") String id);

    @GetMapping("/v3/payments/{id}/identificationField")
    LinhaDigitavelBoletoResponseDto obterLinhaDigitavelBoleto(@PathVariable("id") String id);

    @PostMapping("/v3/payments/{id}/refund")
    EstornoCobrancaResponseDto estornarCobranca(@PathVariable("id") String id, @RequestBody EstornoCobrancaRequestDto request);

    @PostMapping("/v3/payments/{id}/bankSlip/refund")
    EstornoBoletoResponseDto estornarBoleto(@PathVariable("id") String id);

    @GetMapping("/v3/payments")
    ListaCobrancasResponseDto listarCobrancasPorReferencia(@RequestParam("externalReference") String externalReference);

    @DeleteMapping("/v3/payments/{id}")
    void excluirCobranca(@PathVariable("id") String id);
}
