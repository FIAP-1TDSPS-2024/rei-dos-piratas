package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.SerieService;
import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SerieServiceImplTest {

    private SerieRepository repository;
    private SerieService service;

    @BeforeEach
    void setUp() {
        repository = mock(SerieRepository.class);
        when(repository.listAll()).thenReturn(List.of(new Serie(1L, "Naruto"), new Serie(2L, "Pokémon")));
        when(repository.salvar(any())).thenAnswer(inv -> inv.getArgument(0));
        service = new SerieServiceImpl(repository);
    }

    @Test
    void cadastra() {
        assertThat(service.cadastrar("Bleach")).isEqualTo(new Serie(null, "Bleach"));
    }

    @Test
    void recusaNomeRepetidoSemDependerDeAcentoOuMaiuscula() {
        assertThatThrownBy(() -> service.cadastrar("POKEMON")).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe uma série com esse nome.");
        assertThatThrownBy(() -> service.renomear(1L, "pokemon")).isInstanceOf(RegraDeNegocioException.class);
        verify(repository, never()).salvar(any());
    }

    @Test
    void renomearAceitaAjustarOProprioNome() {
        assertThat(service.renomear(1L, "NARUTO")).isEqualTo(new Serie(1L, "NARUTO"));
    }

    @Test
    void renomearSerieInexistenteResponde404() {
        assertThatThrownBy(() -> service.renomear(9L, "Bleach")).isInstanceOf(ResourceNotFoundException.class);
    }
}
