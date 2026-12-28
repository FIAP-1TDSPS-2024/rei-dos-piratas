package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaInformacaoFiscalEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.fiscal.JpaInformacaoFiscalMapper;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaGeneroEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaProdutoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.usuarios.JpaFuncionarioMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

public class JpaProdutoMapper {

    public static Produto toEntity(JpaProdutoEntity jpaProdutoEntity) {
        Produto produto = new Produto(
                jpaProdutoEntity.getId(),
                jpaProdutoEntity.getNome(),
                jpaProdutoEntity.getDescricao(),
                jpaProdutoEntity.getAutor(),
                jpaProdutoEntity.getCategoria(),
                jpaProdutoEntity.getEnderecoImagem(),
                jpaProdutoEntity.getPreco(),
                jpaProdutoEntity.getPrecoOriginal(),
                jpaProdutoEntity.getEstoque(),
                jpaProdutoEntity.getAltura(),
                jpaProdutoEntity.getLargura(),
                jpaProdutoEntity.getProfundidade(),
                jpaProdutoEntity.getPeso(),
                jpaProdutoEntity.getCondicao(),
                JpaFuncionarioMapper.toEntity(jpaProdutoEntity.getFuncionario())
        );
        produto.setAtivo(jpaProdutoEntity.isAtivo());
        produto.setInformacaoFiscal(JpaInformacaoFiscalMapper.toEntity(jpaProdutoEntity.getInformacaoFiscal()));
        produto.setGeneros(jpaProdutoEntity.getGeneros().stream()
                .map(JpaGeneroMapper::toEntity)
                .sorted(Comparator.comparing(Genero::codigo))
                .collect(Collectors.toCollection(ArrayList::new)));
        produto.setSerie(JpaSerieMapper.toEntity(jpaProdutoEntity.getSerie()));
        produto.setNumeroVolume(jpaProdutoEntity.getNumeroVolume());
        return produto;
    }

    public static JpaProdutoEntity toJpaEntity(Produto produto) {
        return new JpaProdutoEntity(
                produto.getId(),
                produto.getNome(),
                produto.getDescricao(),
                produto.getAutor(),
                produto.getCategoria(),
                produto.getEnderecoImagem(),
                produto.getPreco(),
                produto.getPrecoOriginal(),
                produto.getEstoque(),
                produto.getAltura(),
                produto.getLargura(),
                produto.getProfundidade(),
                produto.getPeso(),
                produto.getCondicao(),
                JpaFuncionarioMapper.toJpaEntity(produto.getFuncionario()),
                produto.isAtivo(),
                perfilPorId(produto),
                produto.textoBusca(),
                produto.autorBusca(),
                generos(produto),
                JpaSerieMapper.toJpaEntity(produto.getSerie()),
                produto.getNumeroVolume()
        );
    }

    private static Set<JpaGeneroEntity> generos(Produto produto) {
        return produto.getGeneros() == null
                ? new HashSet<>()
                : produto.getGeneros().stream().map(JpaGeneroMapper::toJpaEntity).collect(Collectors.toCollection(HashSet::new));
    }

    /** O produto só referencia o perfil (sem cascata): basta o id. */
    private static JpaInformacaoFiscalEntity perfilPorId(Produto produto) {
        if (produto.getInformacaoFiscal() == null || produto.getInformacaoFiscal().getId() == null) {
            return null;
        }
        JpaInformacaoFiscalEntity perfil = new JpaInformacaoFiscalEntity();
        perfil.setId(produto.getInformacaoFiscal().getId());
        return perfil;
    }

    private JpaProdutoMapper() {}
}
