package br.com.fiap.rei_dos_piratas.domain.gateway;

import java.math.BigDecimal;

/** Volumes transportados (opcional na nota). */
public record VolumeNotaFiscal(Integer quantidade, String especie, BigDecimal pesoLiquidoKg, BigDecimal pesoBrutoKg) {}
