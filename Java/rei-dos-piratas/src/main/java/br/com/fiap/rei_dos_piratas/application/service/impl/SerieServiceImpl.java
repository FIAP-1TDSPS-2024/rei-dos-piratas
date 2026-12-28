package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import br.com.fiap.rei_dos_piratas.application.service.SerieService;
import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;

import java.util.List;

@Slf4j
public class SerieServiceImpl implements SerieService {

    private final SerieRepository repository;

    public SerieServiceImpl(SerieRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Serie> listar() {
        return repository.listAll();
    }

    @Override
    @Transactional
    public Serie cadastrar(String nome) {
        Serie serie = Serie.nova(nome);
        exigirUnica(serie, repository.listAll());
        Serie salva = repository.salvar(serie);
        log.info("[SERIE] Série ID={} cadastrada", salva.id());
        return salva;
    }

    @Override
    @Transactional
    public Serie renomear(Long id, String nome) {
        List<Serie> cadastradas = repository.listAll();
        Serie atual = cadastradas.stream().filter(serie -> serie.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Série não encontrada."));
        Serie renomeada = atual.renomear(nome);
        exigirUnica(renomeada, cadastradas.stream().filter(serie -> serie != atual).toList());
        log.info("[SERIE] Série ID={} renomeada", id);
        return repository.salvar(renomeada);
    }

    private static void exigirUnica(Serie serie, List<Serie> outras) {
        if (outras.stream().anyMatch(serie::equivale)) {
            throw new RegraDeNegocioException("Já existe uma série com esse nome.");
        }
    }
}
