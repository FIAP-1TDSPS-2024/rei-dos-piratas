package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.CupomService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoRegraCupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Slf4j
public class CupomServiceImpl implements CupomService {

    private final CupomRepository repository;
    private final CatalogoRegraCupomRepository catalogo;
    private final GeneroRepository generos;
    private final UsuarioAtualService usuarioAtual;
    private final Validator validator;
    private final Clock clock;

    public CupomServiceImpl(CupomRepository repository, CatalogoRegraCupomRepository catalogo,
                            GeneroRepository generos, UsuarioAtualService usuarioAtual, Validator validator, Clock clock) {
        this.repository = repository;
        this.catalogo = catalogo;
        this.generos = generos;
        this.usuarioAtual = usuarioAtual;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public Page<Cupom> listar(int pageNumber, int pageSize) {
        return repository.listar(pageNumber, pageSize);
    }

    @Override
    public Cupom buscar(Long id) {
        try {
            return repository.findById(id);
        } catch (NoSuchElementException e) {
            throw new ResourceNotFoundException("Cupom " + id + " não encontrado.");
        }
    }

    @Transactional
    @Override
    public Cupom criar(Cupom cupom) {
        IdentidadeConta autor = usuarioAtual.identidade();
        if (autor.tipo() != TipoConta.FUNCIONARIO) {
            throw new RegraDeNegocioException("Só funcionários cadastram cupons.");
        }
        Cupom novo = cupom.toBuilder().id(null).usos(0).ativo(true).funcionarioId(autor.id())
                .criadoEm(clock.instant()).build();
        Cupom salvo = gravar(novo);
        log.info("[CUPOM] Cupom ID={} criado pelo funcionario ID={} ({} grupo(s))", salvo.getId(), autor.id(),
                salvo.getGrupos().size());
        return salvo;
    }

    @Transactional
    @Override
    public Cupom atualizar(Long id, Cupom alteracao) {
        Cupom salvo = gravar(buscar(id).editar(alteracao));
        log.info("[CUPOM] Cupom ID={} atualizado", id);
        return salvo;
    }

    @Transactional
    @Override
    public Cupom desativar(Long id) {
        Cupom cupom = buscar(id);
        cupom.desativar();
        log.info("[CUPOM] Cupom ID={} desativado", id);
        return repository.salvar(cupom);
    }

    @Transactional
    @Override
    public Cupom reativar(Long id) {
        Cupom cupom = buscar(id);
        cupom.reativar();
        log.info("[CUPOM] Cupom ID={} reativado", id);
        return repository.salvar(cupom);
    }

    @Override
    public CatalogoRegrasCupom catalogo() {
        return catalogo.carregar();
    }

    private void exigirGenerosCadastrados(Cupom cupom) {
        List<String> citados = cupom.getGrupos().stream().flatMap(grupo -> grupo.getRegras().stream())
                .flatMap(regra -> regra.codigosDeGenero().stream()).toList();
        if (citados.isEmpty()) {
            return;
        }
        List<String> cadastrados = generos.listAll().stream().map(Genero::codigo).toList();
        citados.stream().filter(codigo -> !cadastrados.contains(codigo)).findFirst().ifPresent(codigo -> {
            throw new RegraDeNegocioException("O gênero " + codigo + " não está cadastrado.");
        });
    }

    private Cupom gravar(Cupom cupom) {
        Map<String, String> erros = new LinkedHashMap<>();
        for (ConstraintViolation<Cupom> violacao : validator.validate(cupom)) {
            erros.putIfAbsent(violacao.getPropertyPath().toString(), violacao.getMessage());
        }
        if (!erros.isEmpty()) {
            log.warn("[CUPOM] Cupom recusado - {} erro(s) de validacao", erros.size());
            throw new ValidacaoException(erros);
        }
        exigirGenerosCadastrados(cupom);
        return repository.salvar(cupom);
    }
}
