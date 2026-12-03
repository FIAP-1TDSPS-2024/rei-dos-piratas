package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;

/** Identidade ja verificada pelo adaptador do provedor (ex.: ID token do Google validado pelo Spring). */
public record IdentidadeExternaInDto(ProvedorIdentidade provedor, String sujeito, String email,
                                     boolean emailVerificado, String nome) {
    @Override
    public String toString() {
        return "IdentidadeExternaInDto[provedor=" + provedor + ", emailVerificado=" + emailVerificado + "]";
    }
}
