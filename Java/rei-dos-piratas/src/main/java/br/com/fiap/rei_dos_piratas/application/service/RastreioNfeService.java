package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;

public interface RastreioNfeService {
    void processarEvento(EventoNfe evento, String payload);
}
