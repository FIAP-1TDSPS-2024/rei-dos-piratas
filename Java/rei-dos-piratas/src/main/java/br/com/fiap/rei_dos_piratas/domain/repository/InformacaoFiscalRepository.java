package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;

import java.util.List;

/** Perfis fiscais reutilizados pelos produtos. {@code findById} lança NoSuchElementException quando não existe. */
public interface InformacaoFiscalRepository {
    Page<InformacaoFiscal> listAll(int pageNumber, int pageSize);
    /** Todos os perfis, ordenados pelo nome (para o seletor do produto). */
    List<InformacaoFiscal> listarTodos();
    InformacaoFiscal findById(Long id);
    InformacaoFiscal save(InformacaoFiscal informacaoFiscal);
    void delete(Long id);
    long contarProdutos(Long id);
    boolean existeOutroComNome(String nome, Long idIgnorado);
}
