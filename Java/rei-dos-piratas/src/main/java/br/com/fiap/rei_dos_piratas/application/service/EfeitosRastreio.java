package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;

/**
 * O que um evento de rastreio deixa para depois do commit: hoje, o e-mail ao cliente ({@code null} se o evento
 * não mudou nada que o cliente precise saber; evento repetido não gera e-mail de novo).
 */
public record EfeitosRastreio(SolicitacaoEmail email) {

    public static final EfeitosRastreio NENHUM = new EfeitosRastreio(null);
}
