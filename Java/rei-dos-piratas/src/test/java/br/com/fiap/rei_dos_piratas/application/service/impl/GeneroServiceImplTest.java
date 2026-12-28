package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.GeneroService;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GeneroServiceImplTest {

    private GeneroRepository repository;
    private GeneroService service;

    @BeforeEach
    void setUp() {
        repository = mock(GeneroRepository.class);
        when(repository.listAll()).thenReturn(List.of(new Genero(1L, "ACAO", "Ação"), new Genero(2L, "SCI_FI", "Ficção")));
        when(repository.salvar(any())).thenAnswer(inv -> inv.getArgument(0));
        service = new GeneroServiceImpl(repository);
    }

    @Test
    void cadastraComOCodigoGerado() {
        assertThat(service.cadastrar("Isekai")).isEqualTo(new Genero(null, "ISEKAI", "Isekai"));
    }

    @Test
    void recusaNomeOuCodigoRepetidoSemDependerDeAcento() {
        for (String nome : List.of("acao", "FICCAO", "Sci-Fi")) {
            assertThatThrownBy(() -> service.cadastrar(nome)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Já existe um gênero com esse nome.");
        }
        verify(repository, never()).salvar(any());
    }

    @Test
    void renomeiaSemMudarOCodigo() {
        assertThat(service.renomear("ACAO", "Ação e Aventura")).isEqualTo(new Genero(1L, "ACAO", "Ação e Aventura"));
    }

    @Test
    void renomearAceitaAjustarOProprioNomeERecusaODeOutro() {
        assertThat(service.renomear("ACAO", "AÇÃO").nome()).isEqualTo("AÇÃO");
        assertThatThrownBy(() -> service.renomear("ACAO", "ficção")).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void renomearGeneroInexistenteResponde404() {
        assertThatThrownBy(() -> service.renomear("CULINARIA", "Culinária")).isInstanceOf(ResourceNotFoundException.class);
    }
}
