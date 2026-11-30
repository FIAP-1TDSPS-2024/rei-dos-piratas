package br.com.fiap.rei_dos_piratas.interfaces.mapper.fiscal;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto;

public final class NotaFiscalDtoMapper {

    public static NotaFiscalOutDto toDto(NotaFiscal nota) {
        if (nota == null) {
            return null;
        }
        return new NotaFiscalOutDto(nota.getStatus(), nota.getNumero(), nota.getSerie(), nota.getChaveAcesso(),
                nota.getCodigoRejeicao(), nota.getMotivoRejeicao(), nota.getChaveXml() != null);
    }

    private NotaFiscalDtoMapper() {}
}
