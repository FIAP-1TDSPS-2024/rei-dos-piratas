package br.com.fiap.rei_dos_piratas.domain.Enum;

/** Situação da NF-e no nosso sistema (espelha os status do emissor, mais a intenção gravada antes da chamada). */
public enum StatusNotaFiscalEnum {
    /** Gravada antes de chamar o emissor. */
    SOLICITADA,
    /** Aceita pelo emissor, aguardando a SEFAZ. */
    PROCESSANDO,
    /** Autorizada: tem número, série, chave de acesso e protocolo. */
    AUTORIZADA,
    /** Emitida em contingência (EPEC); vira autorizada quando a SEFAZ volta. */
    CONTINGENCIA,
    /** Rejeição definitiva: corrigir o cadastro e emitir de novo. */
    REJEITADA,
    /** Falha transitória do emissor: continuar consultando. */
    ERRO,
    CANCELADA
}
