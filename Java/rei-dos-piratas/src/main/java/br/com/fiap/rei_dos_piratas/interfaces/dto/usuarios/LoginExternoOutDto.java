package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;

import java.time.Instant;

/** Ou a sessao aberta (auth), ou a etapa que falta com o token opaco do login pendente. */
public record LoginExternoOutDto(AuthResponse auth, EtapaLoginExterno etapa, String tokenPendente,
                                 Instant pendenteExpiraEm) {
    public boolean autenticado() {
        return auth != null;
    }

    @Override
    public String toString() {
        return "LoginExternoOutDto[autenticado=" + autenticado() + ", etapa=" + etapa + "]";
    }
}
