package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.GeneroService;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
public class GeneroServiceImpl implements GeneroService {

    private final GeneroRepository repository;

    public GeneroServiceImpl(GeneroRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Genero cadastrar(String nome) {
        Genero genero = Genero.novo(nome);
        exigirUnico(genero, repository.listAll());
        Genero salvo = repository.salvar(genero);
        log.info("[GENERO] Gênero {} cadastrado", salvo.codigo());
        return salvo;
    }

    @Override
    @Transactional
    public Genero renomear(String codigo, String nome) {
        List<Genero> cadastrados = repository.listAll();
        Genero atual = cadastrados.stream().filter(genero -> genero.codigo().equals(codigo)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Gênero não encontrado."));
        Genero renomeado = atual.renomear(nome);
        exigirUnico(renomeado, cadastrados.stream().filter(genero -> genero != atual).toList());
        log.info("[GENERO] Gênero {} renomeado", codigo);
        return repository.salvar(renomeado);
    }

    private static void exigirUnico(Genero genero, List<Genero> outros) {
        if (outros.stream().anyMatch(genero::equivale)) {
            throw new RegraDeNegocioException("Já existe um gênero com esse nome.");
        }
    }
}
