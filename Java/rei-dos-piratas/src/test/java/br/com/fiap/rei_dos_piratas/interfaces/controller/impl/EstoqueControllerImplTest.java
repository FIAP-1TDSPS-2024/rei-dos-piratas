package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.EstoqueService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemEstoqueOutDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class EstoqueControllerImplTest {
    // 23h32 de 28/12 em São Paulo: no UTC já é dia 29
    private static final Instant NOITE = Instant.parse("2026-12-29T02:32:00Z");

    private final EstoqueService service = mock(EstoqueService.class);
    private final ProdutoService produtos = mock(ProdutoService.class);
    private final EstoqueControllerImpl controller = new EstoqueControllerImpl(service, produtos);

    @Test
    void ajusteUsaADiferencaEDevolveADataNoFusoDaLoja() {
        when(service.ajustar(1L, -2)).thenReturn(new AjusteEstoque(1L, 10, 8, null, NOITE));

        assertThat(controller.atualizar(new EstoqueInDto(1L, -2, null, null)))
                .isEqualTo(new AjusteEstoqueOutDto(1L, 10, 8, null, OffsetDateTime.parse("2026-12-28T23:32:00-03:00")));
    }

    @Test
    void valorDigitadoUsaOEsperadoEValorIgualVoltaSemData() {
        when(service.definir(1L, 10, 10)).thenReturn(new AjusteEstoque(1L, 10, 10, null, null));

        assertThat(controller.atualizar(new EstoqueInDto(1L, null, 10, 10)).atualizadoEm()).isNull();
    }

    @Test
    void pedidoAmbiguoOuIncompletoERecusado() {
        for (EstoqueInDto mudanca : List.of(
                new EstoqueInDto(1L, 1, 5, 4), new EstoqueInDto(1L, 1, 5, null), new EstoqueInDto(1L, null, 5, null),
                new EstoqueInDto(1L, null, null, 4), new EstoqueInDto(1L, null, null, null), new EstoqueInDto(null, 1, null, null))) {
            assertThatThrownBy(() -> controller.atualizar(mudanca)).isInstanceOf(RegraDeNegocioException.class);
        }
        verifyNoInteractions(service);
    }

    @Test
    void linhaDaTelaTrazSerieImagemEUltimoAjuste() {
        Produto produto = new Produto();
        produto.setId(1L);
        produto.setNome("Naruto 3");
        produto.setSerie(new Serie(5L, "Naruto"));
        produto.setNumeroVolume(3);
        produto.setCondicao(CondicaoEnum.USADO);
        produto.setPreco(new BigDecimal("19.90"));
        produto.setEstoque(8);
        produto.setEnderecoImagem("chave");
        Produto semSerie = new Produto();
        semSerie.setId(2L);
        FiltroEstoque filtro = new FiltroEstoque(FiltroProduto.vazio(), false, false, null, null);
        when(produtos.urlDaImagem("chave")).thenReturn("https://imagem");
        when(service.pesquisar(filtro, 0, 50)).thenReturn(new Page<>(1, 0, List.of(
                new ProdutoEmEstoque(produto, new AjusteEstoque(1L, 10, 8, "Ana", NOITE)), new ProdutoEmEstoque(semSerie, null)), 2L));

        Page<ItemEstoqueOutDto> pagina = controller.pesquisar(filtro, 0, 50);

        ItemEstoqueOutDto linha = pagina.pageItems().getFirst();
        assertThat(linha.serie()).isEqualTo("Naruto");
        assertThat(linha.numeroVolume()).isEqualTo(3);
        assertThat(linha.urlImagem()).isEqualTo("https://imagem");
        assertThat(linha.ultimoAjuste().funcionario()).isEqualTo("Ana");
        assertThat(pagina.pageItems().getLast().serie()).isNull();
        assertThat(pagina.pageItems().getLast().ultimoAjuste()).isNull();
        assertThat(pagina.totalItems()).isEqualTo(2L);
    }
}
