package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaGeneroMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaGeneroEntityRepository;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Transactional(readOnly = true)
public class GeneroRepositoryImpl implements GeneroRepository {

    private final JpaGeneroEntityRepository repository;

    public GeneroRepositoryImpl(JpaGeneroEntityRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Genero> listAll() {
        return repository.findAll(Sort.by("codigo")).stream().map(JpaGeneroMapper::toEntity).toList();
    }

    @Override
    @Transactional
    public Genero salvar(Genero genero) {
        return JpaGeneroMapper.toEntity(repository.saveAndFlush(JpaGeneroMapper.toJpaEntity(genero)));
    }
}
