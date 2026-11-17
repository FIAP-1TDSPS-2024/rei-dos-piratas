package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class InformacaoFiscalServiceImplTest {

    private static final Ncm NCM = new Ncm(49030000L, "Álbuns infantis", null);
    private static final OrigemMercadoria ORIGEM = new OrigemMercadoria(0L, "Nacional", null);
    private static final Cfop CFOP_5102 = new Cfop(5102L, "Venda no estado", null);
    private static final Cfop CFOP_6102 = new Cfop(6102L, "Venda para outro estado", null);
    private static final Csosn CSOSN_102 = new Csosn(102L, "Sem crédito", null);
    private static final UnidadeComercial UN = new UnidadeComercial(1L, "UN", "Unidade", null);
    private static final CstPisCofins CST_49 = new CstPisCofins(49L, "Outras saídas", null);

    private InformacaoFiscalRepository repository;
    private CatalogoFiscalRepository catalogo;
    private InformacaoFiscalServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(InformacaoFiscalRepository.class);
        catalogo = mock(CatalogoFiscalRepository.class);
        when(catalogo.ncm(49030000L)).thenReturn(Optional.of(NCM));
        when(catalogo.origem(0L)).thenReturn(Optional.of(ORIGEM));
        when(catalogo.cfop(5102L)).thenReturn(Optional.of(CFOP_5102));
        when(catalogo.cfop(6102L)).thenReturn(Optional.of(CFOP_6102));
        when(catalogo.csosn(102L)).thenReturn(Optional.of(CSOSN_102));
        when(catalogo.unidade(1L)).thenReturn(Optional.of(UN));
        when(catalogo.cstPisCofins(49L)).thenReturn(Optional.of(CST_49));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service = new InformacaoFiscalServiceImpl(repository, catalogo, Validation.buildDefaultValidatorFactory().getValidator());
    }

    /** Como chega da API ou do formulário: só os ids dos códigos. */
    private InformacaoFiscal pedidoComIds(Long id, String nome, long cfopEstadual) {
        return new InformacaoFiscal(id, nome, "Descrição",
                new Ncm(49030000L, null, null), new OrigemMercadoria(0L, null, null),
                new Cfop(cfopEstadual, null, null), new Cfop(6102L, null, null), new Csosn(102L, null, null),
                new UnidadeComercial(1L, null, null, null), new CstPisCofins(49L, null, null),
                new CstPisCofins(49L, null, null), null);
    }

    @Test
    void createGravaComOsCodigosCadastrados() {
        InformacaoFiscal criado = service.create(pedidoComIds(null, "Mangá Shopee", 5102L));

        assertThat(criado.getNcm()).isEqualTo(NCM);
        assertThat(criado.getCfopEstadual().nome()).isEqualTo("Venda no estado");
        assertThat(criado.getUnidade().sigla()).isEqualTo("UN");
        verify(repository).save(any());
    }

    @Test
    void createRecusaCodigoQueNaoExisteNoCatalogo() {
        when(catalogo.cfop(5999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(pedidoComIds(null, "Mangá Shopee", 5999L)))
                .isInstanceOf(ValidacaoException.class)
                .satisfies(e -> assertThat(((ValidacaoException) e).getErros())
                        .containsEntry("cfopEstadual", "CFOP 5999 não cadastrado"));
        verify(repository, never()).save(any());
    }

    @Test
    void createRecusaRegraFiscalViolada() {
        when(catalogo.cfop(6108L)).thenReturn(Optional.of(new Cfop(6108L, "Venda a não contribuinte", null)));

        assertThatThrownBy(() -> service.create(pedidoComIds(null, "Mangá Shopee", 6108L)))
                .isInstanceOf(ValidacaoException.class)
                .satisfies(e -> assertThat(((ValidacaoException) e).getErros().values())
                        .contains("O CFOP de venda no mesmo estado deve começar com 5"));
        verify(repository, never()).save(any());
    }

    @Test
    void createRecusaCodigoObrigatorioAusente() {
        InformacaoFiscal pedido = pedidoComIds(null, "Mangá Shopee", 5102L);
        pedido.setNcm(null);

        assertThatThrownBy(() -> service.create(pedido))
                .isInstanceOf(ValidacaoException.class)
                .satisfies(e -> assertThat(((ValidacaoException) e).getErros()).containsKey("ncm"));
    }

    @Test
    void createRecusaNomeRepetido() {
        when(repository.existeOutroComNome("Padrão Shopee", null)).thenReturn(true);

        assertThatThrownBy(() -> service.create(pedidoComIds(null, "Padrão Shopee", 5102L)))
                .isInstanceOf(UniqueKeyDuplicatedException.class)
                .hasMessageContaining("Padrão Shopee");
        verify(repository, never()).save(any());
    }

    @Test
    void updateDePerfilInexistenteResponde404() {
        when(repository.findById(99L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.update(pedidoComIds(99L, "Outro", 5102L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void updateIgnoraONomeDoProprioPerfilNaChecagemDeRepetido() {
        when(repository.findById(1L)).thenReturn(pedidoComIds(1L, "Padrão Shopee", 5102L));
        when(repository.existeOutroComNome("Padrão Shopee", 1L)).thenReturn(false);

        InformacaoFiscal atualizado = service.update(pedidoComIds(1L, "Padrão Shopee", 5102L));

        assertThat(atualizado.getId()).isEqualTo(1L);
    }

    @Test
    void findByIdInexistenteResponde404() {
        when(repository.findById(99L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.findById(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteDePerfilEmUsoEhRecusado() {
        when(repository.findById(1L)).thenReturn(pedidoComIds(1L, "Padrão Shopee", 5102L));
        when(repository.contarProdutos(1L)).thenReturn(3L);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("3 produto(s)");
        verify(repository, never()).delete(anyLong());
    }

    @Test
    void deleteDePerfilSemProdutosRemove() {
        when(repository.findById(2L)).thenReturn(pedidoComIds(2L, "Sem uso", 5102L));
        when(repository.contarProdutos(2L)).thenReturn(0L);

        service.delete(2L);

        verify(repository).delete(2L);
    }

    @Test
    void deleteDePerfilInexistenteResponde404() {
        when(repository.findById(99L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.delete(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void catalogoReuneTodosOsCodigos() {
        when(catalogo.listarNcms()).thenReturn(List.of(NCM));
        when(catalogo.listarCfops()).thenReturn(List.of(CFOP_5102, CFOP_6102));
        when(catalogo.listarUnidades()).thenReturn(List.of(UN));

        CatalogoFiscal resultado = service.catalogo();

        assertThat(resultado.ncms()).containsExactly(NCM);
        assertThat(resultado.cfops()).hasSize(2);
        assertThat(resultado.unidades()).containsExactly(UN);
    }
}
