package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaSerieMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaSerieEntityRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Transactional(readOnly = true)
public class SerieRepositoryImpl implements SerieRepository {

    private final JpaSerieEntityRepository repository;

    public SerieRepositoryImpl(JpaSerieEntityRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Serie> listAll() {
        return repository.findAllByOrderByNomeBusca().stream().map(JpaSerieMapper::toEntity).toList();
    }

    @Override
    @Transactional
    public Serie salvar(Serie serie) {
        return JpaSerieMapper.toEntity(repository.saveAndFlush(JpaSerieMapper.toJpaEntity(serie)));
    }
}
