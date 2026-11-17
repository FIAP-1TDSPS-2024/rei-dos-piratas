package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.InformacaoFiscalService;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InformacaoFiscalControllerImplTest {

    private final InformacaoFiscalService service = mock(InformacaoFiscalService.class);
    private final InformacaoFiscalControllerImpl controller = new InformacaoFiscalControllerImpl(service);

    private InformacaoFiscal perfil() {
        return new InformacaoFiscal(1L, "Padrão Shopee", "Atual", new Ncm(49030000L, "Álbuns infantis", null),
                new OrigemMercadoria(0L, "Nacional", null), new Cfop(5102L, "Venda", null), new Cfop(6102L, "Venda", null),
                new Csosn(102L, "Sem crédito", null), new UnidadeComercial(1L, "UN", "Unidade", null),
                new CstPisCofins(1L, "Alíquota básica", null), new CstPisCofins(49L, "Outras saídas", null), null);
    }

    @Test
    void saidaTrazOsCodigosComoVaoNaNota() {
        when(service.findById(1L)).thenReturn(perfil());

        InformacaoFiscalOutDto dto = controller.findById(1L);

        assertThat(dto.ncm().codigo()).isEqualTo("49030000");
        assertThat(dto.origem().codigo()).isEqualTo("0");
        assertThat(dto.cstPis().codigo()).isEqualTo("01");
        assertThat(dto.unidade().codigo()).isEqualTo("UN");
        assertThat(dto.unidade().id()).isEqualTo(1L);
        assertThat(dto.cest()).isNull();
    }

    @Test
    void entradaVaiAoServicoSoComOsIds() {
        when(service.create(any())).thenReturn(perfil());

        controller.create(new InformacaoFiscalInDto("Padrão Shopee", "Atual", 49030000L, 0L, 5102L, 6102L, 102L,
                1L, 49L, 49L, null));

        ArgumentCaptor<InformacaoFiscal> enviado = ArgumentCaptor.forClass(InformacaoFiscal.class);
        verify(service).create(enviado.capture());
        assertThat(enviado.getValue().getId()).isNull();
        assertThat(enviado.getValue().getNcm().id()).isEqualTo(49030000L);
        assertThat(enviado.getValue().getCfopInterestadual().id()).isEqualTo(6102L);
        assertThat(enviado.getValue().getUnidade().id()).isEqualTo(1L);
        assertThat(enviado.getValue().getCest()).isNull();
    }

    @Test
    void entradaSemUmCodigoChegaVaziaParaOServicoValidar() {
        when(service.create(any())).thenReturn(perfil());

        controller.create(new InformacaoFiscalInDto("Sem NCM", null, null, 0L, 5102L, 6102L, 102L, 1L, 49L, 49L, null));

        ArgumentCaptor<InformacaoFiscal> enviado = ArgumentCaptor.forClass(InformacaoFiscal.class);
        verify(service).create(enviado.capture());
        assertThat(enviado.getValue().getNcm()).isNull();
    }

    @Test
    void updateUsaOIdDoCaminho() {
        when(service.update(any())).thenReturn(perfil());

        controller.update(7L, new InformacaoFiscalInDto("Outro", null, 49030000L, 0L, 5102L, 6102L, 102L, 1L, 49L, 49L, null));

        ArgumentCaptor<InformacaoFiscal> enviado = ArgumentCaptor.forClass(InformacaoFiscal.class);
        verify(service).update(enviado.capture());
        assertThat(enviado.getValue().getId()).isEqualTo(7L);
    }

    @Test
    void catalogoConverteCodigosEUnidades() {
        when(service.catalogo()).thenReturn(new CatalogoFiscal(List.of(new Ncm(49030000L, "Álbuns", null)), List.of(),
                List.of(), List.of(), List.of(new CstPisCofins(1L, "Básica", null)), List.of(),
                List.of(new UnidadeComercial(2L, "KG", "Quilograma", null))));

        var catalogo = controller.catalogo();

        assertThat(catalogo.ncms()).singleElement().satisfies(n -> assertThat(n.codigo()).isEqualTo("49030000"));
        assertThat(catalogo.cstsPisCofins()).singleElement().satisfies(c -> assertThat(c.codigo()).isEqualTo("01"));
        assertThat(catalogo.unidades()).singleElement().satisfies(u -> {
            assertThat(u.id()).isEqualTo(2L);
            assertThat(u.codigo()).isEqualTo("KG");
        });
    }
}
