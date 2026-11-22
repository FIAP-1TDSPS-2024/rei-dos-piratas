package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

public enum SysVeloxNfePaymentEnum {
    cheque,
    cartao_credito,
    cartao_debito,
    credito_loja,
    vale_alimentacao,
    vale_refeicao,
    vale_presente,
    vale_combustivel,
    boleto,
    deposito_bancario,
    pix,
    transferencia,
    sem_pagamento,
    outros
}
