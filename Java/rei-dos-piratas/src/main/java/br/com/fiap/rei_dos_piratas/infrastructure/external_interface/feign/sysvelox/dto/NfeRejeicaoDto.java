package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

/** Bloco {@code rejeicao}: só existe nos status rejected e error. */
public record NfeRejeicaoDto(String codigo, String motivo) {}
