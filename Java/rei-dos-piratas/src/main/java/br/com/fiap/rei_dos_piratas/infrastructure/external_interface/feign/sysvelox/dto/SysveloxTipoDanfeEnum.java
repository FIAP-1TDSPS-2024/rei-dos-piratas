package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

/** Formato do PDF em GET /v1/notas/{id}/danfe (query {@code tipo}; padrão da API: térmica). */
public enum SysveloxTipoDanfeEnum {
    A4("a4"),
    TERMICA("termica");

    private final String valorApi;

    SysveloxTipoDanfeEnum(String valorApi) {
        this.valorApi = valorApi;
    }

    /** Valor aceito pela API no parâmetro {@code tipo}. */
    public String valorApi() {
        return valorApi;
    }
}
