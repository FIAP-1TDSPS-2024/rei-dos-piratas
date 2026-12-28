package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.application.service.CupomService;
import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.GrupoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.RegraCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CondicaoDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.GrupoCondicoesDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CupomControllerImplTest {

    private static final Instant INICIO = Instant.parse("2026-12-20T03:00:00Z");
    private static final Instant FIM = Instant.parse("2027-01-20T03:00:00Z");

    private CupomService service;
    private CupomControllerImpl controller;

    @BeforeEach
    void setUp() {
        service = mock(CupomService.class);
        controller = new CupomControllerImpl(service);
        when(service.criar(any())).thenAnswer(inv -> ((Cupom) inv.getArgument(0)).toBuilder().id(1L).build());
        when(service.atualizar(any(), any())).thenAnswer(inv -> ((Cupom) inv.getArgument(1)).toBuilder()
                .id(inv.getArgument(0)).build());
    }

    private static CupomInDto entrada(String alvo, String tipo, List<GrupoCondicoesDto> grupos) {
        return new CupomInDto("natal", "Natal", alvo, tipo, new BigDecimal("15"), new BigDecimal("40.00"), INICIO, FIM,
                100, 1, grupos);
    }

    private static List<GrupoCondicoesDto> grupos(CondicaoDto... condicoes) {
        return List.of(new GrupoCondicoesDto(List.of(condicoes)));
    }

    private Cupom enviadoAoServico() {
        ArgumentCaptor<Cupom> captor = ArgumentCaptor.forClass(Cupom.class);
        verify(service).criar(captor.capture());
        return captor.getValue();
    }

    @Test
    void criacaoConverteOsDadosEOsGruposNaOrdem() {
        CupomInDto dto = entrada("ITENS", "PERCENTUAL", List.of(
                new GrupoCondicoesDto(List.of(new CondicaoDto("PRODUTO_CATEGORIA", "EM_LISTA", "ACAO;DRAMA"),
                        new CondicaoDto("PEDIDO_SUBTOTAL", "MAIOR_OU_IGUAL", "100"))),
                new GrupoCondicoesDto(List.of(new CondicaoDto("CLIENTE_PEDIDOS_ANTERIORES", "IGUAL", "0")))));

        CupomOutDto criado = controller.criar(dto);

        Cupom cupom = enviadoAoServico();
        assertThat(cupom.getCodigo()).isEqualTo("NATAL");
        assertThat(cupom.getAlvo()).isEqualTo(AlvoDescontoEnum.ITENS);
        assertThat(cupom.getTipoDesconto()).isEqualTo(TipoDescontoEnum.PERCENTUAL);
        assertThat(cupom.getValor()).isEqualByComparingTo("15");
        assertThat(cupom.getValorMaximoDesconto()).isEqualByComparingTo("40.00");
        assertThat(cupom.getValidoDe()).isEqualTo(INICIO);
        assertThat(cupom.getValidoAte()).isEqualTo(FIM);
        assertThat(cupom.getLimiteUsos()).isEqualTo(100);
        assertThat(cupom.getLimiteUsosPorCliente()).isEqualTo(1);
        assertThat(cupom.getGrupos()).extracting(GrupoRegraCupom::getOrdem).containsExactly(1, 2);
        assertThat(cupom.getGrupos().get(0).getRegras()).extracting(RegraCupom::getCampo)
                .containsExactly(CampoRegraCupom.PRODUTO_CATEGORIA, CampoRegraCupom.PEDIDO_SUBTOTAL);

        assertThat(criado.id()).isEqualTo(1L);
        assertThat(criado.alvo()).isEqualTo("ITENS");
        assertThat(criado.grupos()).hasSize(2);
        assertThat(criado.grupos().get(0).ordem()).isEqualTo(1);
        assertThat(criado.grupos().get(0).condicoes())
                .containsExactly(new CondicaoDto("PRODUTO_CATEGORIA", "EM_LISTA", "ACAO;DRAMA"),
                        new CondicaoDto("PEDIDO_SUBTOTAL", "MAIOR_OU_IGUAL", "100"));
    }

    @Test
    void semGruposViraCupomSemCondicoes() {
        controller.criar(entrada("FRETE", "PERCENTUAL", null));

        assertThat(enviadoAoServico().getGrupos()).isEmpty();
    }

    @Test
    void alvoETipoVaziosFicamParaAValidacaoDoDominio() {
        controller.criar(entrada(" ", null, List.of()));

        Cupom cupom = enviadoAoServico();
        assertThat(cupom.getAlvo()).isNull();
        assertThat(cupom.getTipoDesconto()).isNull();
    }

    @Test
    void alvoDesconhecidoERecusado() {
        assertThatThrownBy(() -> controller.criar(entrada("TUDO", "PERCENTUAL", List.of())))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Alvo do desconto inválido: TUDO.");
        verifyNoInteractions(service);
    }

    @Test
    void tipoDeDescontoDesconhecidoERecusado() {
        assertThatThrownBy(() -> controller.criar(entrada("ITENS", "BRINDE", List.of())))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Tipo de desconto inválido: BRINDE.");
    }

    @Test
    void campoDesconhecidoERecusado() {
        assertThatThrownBy(() -> controller.criar(entrada("ITENS", "PERCENTUAL",
                grupos(new CondicaoDto("CLIENTE_SEXO", "IGUAL", "F")))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Campo de condição desconhecido: CLIENTE_SEXO.");
    }

    @Test
    void operadorDesconhecidoERecusado() {
        assertThatThrownBy(() -> controller.criar(entrada("ITENS", "PERCENTUAL",
                grupos(new CondicaoDto("PEDIDO_SUBTOTAL", "PARECIDO", "10")))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Operador de condição desconhecido: PARECIDO.");
    }

    @Test
    void condicaoSemCampoOuOperadorUsaAMensagemDoDominio() {
        assertThatThrownBy(() -> controller.criar(entrada("ITENS", "PERCENTUAL",
                grupos(new CondicaoDto("", null, "10")))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A condição precisa de campo e operador.");
    }

    @Test
    void grupoSemCondicoesERecusado() {
        assertThatThrownBy(() -> controller.criar(entrada("ITENS", "PERCENTUAL",
                List.of(new GrupoCondicoesDto(null)))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Cada grupo precisa de ao menos uma condição.");
    }

    @Test
    void atualizacaoLevaOId() {
        CupomOutDto atualizado = controller.atualizar(9L, entrada("ITENS", "VALOR_FIXO", List.of()));

        verify(service).atualizar(eq(9L), argThat(cupom -> cupom.getTipoDesconto() == TipoDescontoEnum.VALOR_FIXO));
        assertThat(atualizado.id()).isEqualTo(9L);
    }

    @Test
    void cupomComUsoSaiMarcadoComoUsado() {
        Cupom usado = Cupom.builder().id(2L).codigo("USADO").alvo(AlvoDescontoEnum.FRETE)
                .tipoDesconto(TipoDescontoEnum.PERCENTUAL).valor(BigDecimal.TEN).validoDe(INICIO)
                .validoAte(FIM.plus(Duration.ofDays(1))).usos(3).ativo(true).criadoEm(INICIO).build();
        when(service.listar(0, 20)).thenReturn(new Page<>(1, 0, List.of(usado)));

        Page<CupomOutDto> pagina = controller.listar(0, 20);

        assertThat(pagina.numberOfPages()).isEqualTo(1);
        CupomOutDto dto = pagina.pageItems().get(0);
        assertThat(dto.usado()).isTrue();
        assertThat(dto.usos()).isEqualTo(3);
        assertThat(dto.alvo()).isEqualTo("FRETE");
        assertThat(dto.criadoEm()).isEqualTo(INICIO);
    }

    @Test
    void desativarEReativarDelegam() {
        Cupom cupom = Cupom.builder().id(2L).codigo("X01").ativo(false).build();
        when(service.desativar(2L)).thenReturn(cupom);
        when(service.reativar(2L)).thenReturn(cupom.toBuilder().ativo(true).build());

        assertThat(controller.desativar(2L).ativo()).isFalse();
        assertThat(controller.reativar(2L).ativo()).isTrue();
    }

    @Test
    void catalogoTrazOpcoesDosEnumsEBooleanosETiposDosOperadores() {
        when(service.catalogo()).thenReturn(new CatalogoRegrasCupom(
                List.of(new CatalogoRegrasCupom.Campo(CampoRegraCupom.PRODUTO_CONDICAO, "Condição"),
                        new CatalogoRegrasCupom.Campo(CampoRegraCupom.CLIENTE_EMAIL_CONFIRMADO, "E-mail confirmado"),
                        new CatalogoRegrasCupom.Campo(CampoRegraCupom.PEDIDO_SUBTOTAL, "Subtotal"),
                        new CatalogoRegrasCupom.Campo(CampoRegraCupom.PRODUTO_GENERO, "Gênero")),
                List.of(new CatalogoRegrasCupom.Operador(OperadorRegraCupom.ENTRE, "está no intervalo")), List.of(new Genero(1L, "ACAO", "Ação"))));

        CatalogoRegrasCupomOutDto catalogo = controller.catalogo();

        assertThat(catalogo.campos()).containsExactly(
                new CatalogoRegrasCupomOutDto.CampoOutDto("PRODUTO_CONDICAO", "Condição", "PRODUTO", "ENUM",
                        List.of("NOVO", "USADO")),
                new CatalogoRegrasCupomOutDto.CampoOutDto("CLIENTE_EMAIL_CONFIRMADO", "E-mail confirmado", "CLIENTE",
                        "BOOLEANO", List.of("true", "false")),
                new CatalogoRegrasCupomOutDto.CampoOutDto("PEDIDO_SUBTOTAL", "Subtotal", "PEDIDO", "NUMERO", List.of()),
                new CatalogoRegrasCupomOutDto.CampoOutDto("PRODUTO_GENERO", "Gênero", "PRODUTO", "GENERO", List.of("ACAO")));
        assertThat(catalogo.operadores()).containsExactly(new CatalogoRegrasCupomOutDto.OperadorOutDto(
                "ENTRE", "está no intervalo", List.of("NUMERO", "DATA"), "DOIS"));
    }
}
