package br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;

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
                        produto.getInformacaoFiscal() == null ? null : produto.getInformacaoFiscal().getNome());
    }

    private ProdutoDtoMapper() {}
}
