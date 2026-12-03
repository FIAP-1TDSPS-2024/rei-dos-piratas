package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;

/** Conta do cliente num provedor externo, identificada pelo "sub" do provedor. Filha de Cliente. */
public record VinculoLoginExterno(ProvedorIdentidade provedor, String sujeito) {
}
