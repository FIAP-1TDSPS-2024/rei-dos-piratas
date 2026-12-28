package br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;

import java.util.List;

public class ProdutoDtoMapper {

    public static Produto toEntity(ProdutoInDto produtoDto) {
        if (produtoDto == null) {
            return null;
        }
        Produto produto = new Produto(
                produtoDto.id(),
                produtoDto.nome(),
                produtoDto.descricao(),
                produtoDto.autor(),
                produtoDto.categoria(),
                produtoDto.enderecoImagem(),
                produtoDto.preco(),
                produtoDto.precoOriginal(),
                produtoDto.estoque(),
                produtoDto.altura(),
                produtoDto.largura(),
                produtoDto.profundidade(),
                produtoDto.peso(),
                produtoDto.condicao(),
                null
                );
        if (produtoDto.generos() != null) {
            // Só os códigos: o serviço troca pelos gêneros cadastrados
            produto.setGeneros(produtoDto.generos().stream().map(Genero::valueOf).toList());
        }
        if (produtoDto.serieId() != null) {
            // Só o id (0 = sem série): o serviço troca pela série cadastrada
            produto.setSerie(Serie.comId(produtoDto.serieId()));
        }
        produto.setNumeroVolume(produtoDto.numeroVolume());
        if (produtoDto.informacaoFiscalId() != null) {
            // Só o id: o serviço troca pelo perfil cadastrado
            InformacaoFiscal perfil = new InformacaoFiscal();
            perfil.setId(produtoDto.informacaoFiscalId());
            produto.setInformacaoFiscal(perfil);
        }
        return produto;
    }

    public static ProdutoOutDto toDto(Produto produto) {
        if (produto == null) {
            return null;
        }

        return new ProdutoOutDto(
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
                produto.getCondicao()
        ).comAtivo(produto.isAtivo())
                .comInformacaoFiscal(produto.getInformacaoFiscal() == null ? null : produto.getInformacaoFiscal().getId(),
                        produto.getInformacaoFiscal() == null ? null : produto.getInformacaoFiscal().getNome())
                .comSerie(produto.getSerie() == null ? null : toDto(produto.getSerie()), produto.getNumeroVolume())
                .comGeneros(produto.getGeneros() == null ? List.of()
                        : produto.getGeneros().stream().map(ProdutoDtoMapper::toDto).toList());
    }

    public static GeneroOutDto toDto(Genero genero) {
        return new GeneroOutDto(genero.codigo(), genero.nome());
    }

    public static SerieOutDto toDto(Serie serie) {
        return new SerieOutDto(serie.id(), serie.nome());
    }

    private ProdutoDtoMapper() {}
}
