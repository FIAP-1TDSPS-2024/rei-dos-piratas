package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;

import java.math.BigDecimal;
import java.util.List;

/** DTO de entrada — apenas transporta dados, sem anotações de validação. */
public record ProdutoInDto(
        Long id,
        String nome,
        String descricao,
        String autor,
        CategoriaEnum categoria,
        String enderecoImagem,
        BigDecimal preco,
        BigDecimal precoOriginal,
        int estoque,
        BigDecimal altura,
        BigDecimal largura,
        BigDecimal profundidade,
        BigDecimal peso,
        CondicaoEnum condicao,
        Long funcionarioId,
        /** Perfil fiscal do produto (obrigatório). */
        Long informacaoFiscalId,
        /** Códigos dos gêneros. Nulo = não informado: o cadastro usa só o principal e a edição mantém os atuais. */
        @JsonDeserialize(contentUsing = CodigoGeneroDeserializer.class)
        List<String> generos,
        /** Nulo = não informada: a edição mantém a série e o volume atuais. 0 tira o produto da série. */
        Long serieId,
        Integer numeroVolume
) {
    /** Sem série. */
    public ProdutoInDto(Long id, String nome, String descricao, String autor, CategoriaEnum categoria,
                        String enderecoImagem, BigDecimal preco, BigDecimal precoOriginal, int estoque,
                        BigDecimal altura, BigDecimal largura, BigDecimal profundidade, BigDecimal peso,
                        CondicaoEnum condicao, Long funcionarioId, Long informacaoFiscalId, List<String> generos) {
        this(id, nome, descricao, autor, categoria, enderecoImagem, preco, precoOriginal, estoque, altura, largura,
                profundidade, peso, condicao, funcionarioId, informacaoFiscalId, generos, null, null);
    }

    /** Sem perfil fiscal (o serviço recusa ao gravar). */
    public ProdutoInDto(Long id, String nome, String descricao, String autor, CategoriaEnum categoria,
                        String enderecoImagem, BigDecimal preco, BigDecimal precoOriginal, int estoque,
                        BigDecimal altura, BigDecimal largura, BigDecimal profundidade, BigDecimal peso,
                        CondicaoEnum condicao, Long funcionarioId) {
        this(id, nome, descricao, autor, categoria, enderecoImagem, preco, precoOriginal, estoque, altura, largura,
                profundidade, peso, condicao, funcionarioId, null, null);
    }
}
