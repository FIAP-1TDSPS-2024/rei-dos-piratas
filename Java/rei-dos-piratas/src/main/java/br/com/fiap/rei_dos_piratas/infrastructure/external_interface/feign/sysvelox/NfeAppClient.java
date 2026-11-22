package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox;

import br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal.NfeFeignConfig;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.NfeCancelamentoRequestDto;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.NfeCancelamentoResponseDto;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.NfeDocumentoResponseDto;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.NfeRequestDto;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.NfeResponseDto;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.SysveloxTipoDanfeEnum;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/** Cliente da SysVelox Fiscal API (NF-e modelo 55). */
@FeignClient(contextId = "nfe-app", name = "nfe-api", configuration = NfeFeignConfig.class)
public interface NfeAppClient {

    /**
     * Emissão assíncrona (202). A {@code idempotencyKey} precisa ser estável por operação
     * (ex.: {@code nfe-pedido-10}): repetir com a mesma chave e o mesmo corpo não duplica a nota.
     */
    @PostMapping("/v1/nfe")
    NfeResponseDto emitirNfe(@RequestHeader("Idempotency-Key") String idempotencyKey,
                             @RequestBody NfeRequestDto request);

    @GetMapping("/v1/notas/{id}")
    NfeDocumentoResponseDto consultarNfe(@PathVariable("id") String id);

    /** XML autorizado (404 XML_NOT_AVAILABLE antes de authorized). */
    @GetMapping(value = "/v1/notas/{id}/xml", produces = "application/xml")
    byte[] baixarXml(@PathVariable("id") String id);

    /** PDF do DANFE (404 DANFE_NOT_AVAILABLE antes de authorized/contingencia). */
    default byte[] baixarDanfe(String id, SysveloxTipoDanfeEnum tipo) {
        return baixarDanfePdf(id, tipo.valorApi());
    }

    /** Use {@link #baixarDanfe}: o Spring converteria o enum pelo nome ({@code A4}), não pelo valor da API. */
    @GetMapping(value = "/v1/notas/{id}/danfe", produces = "application/pdf")
    byte[] baixarDanfePdf(@PathVariable("id") String id, @RequestParam("tipo") String tipo);

    @PostMapping("/v1/notas/{id}/cancelamento")
    NfeCancelamentoResponseDto cancelarNfe(@PathVariable("id") String id,
                                           @RequestBody NfeCancelamentoRequestDto request);
}
