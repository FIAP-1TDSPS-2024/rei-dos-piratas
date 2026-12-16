package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CupomWebFormTest {

    private static CupomWebForm.CondicaoForm condicao(String campo, String operador, String valor) {
        CupomWebForm.CondicaoForm condicao = new CupomWebForm.CondicaoForm();
        condicao.setCampo(campo);
        condicao.setOperador(operador);
        condicao.setValor(valor);
        return condicao;
    }

    private static CupomWebForm.GrupoForm grupo(CupomWebForm.CondicaoForm... condicoes) {
        CupomWebForm.GrupoForm grupo = new CupomWebForm.GrupoForm();
        grupo.setCondicoes(new ArrayList<>(Arrays.asList(condicoes)));
        return grupo;
    }

    private static CupomWebForm form() {
        CupomWebForm form = new CupomWebForm();
        form.setCodigo("natal");
        form.setDescricao("Natal");
        form.setAlvo("ITENS");
        form.setTipoDesconto("PERCENTUAL");
        form.setValor(new BigDecimal("15"));
        form.setValidoDe("2026-12-20T00:00");
        form.setValidoAte("2027-01-20T00:00");
        form.setLimiteUsos(100);
        form.setLimiteUsosPorCliente(1);
        return form;
    }

    private static CupomOutDto usado() {
        return new CupomOutDto(4L, "ANTIGO", "Antigo", "FRETE", "VALOR_FIXO", new BigDecimal("12.00"), null,
                Instant.parse("2026-11-01T03:00:00Z"), Instant.parse("2026-12-01T03:00:00Z"), 10, 3, null, true, true,
                Instant.parse("2026-10-30T12:00:00Z"), List.of(new CupomOutDto.GrupoCondicoesOutDto(1,
                List.of(new CondicaoDto("PEDIDO_UF_ENTREGA", "IGUAL", "SP")))));
    }

    @Test
    void datasDoFormularioSaoHorariosDeSaoPaulo() {
        CupomInDto dto = form().toInDto(null);

        assertThat(dto.validoDe()).isEqualTo(Instant.parse("2026-12-20T03:00:00Z"));
        assertThat(dto.validoAte()).isEqualTo(Instant.parse("2027-01-20T03:00:00Z"));
    }

    @Test
    void dataVaziaOuInvalidaViraNulaParaAValidacaoDoDominio() {
        CupomWebForm form = form();
        form.setValidoDe("");
        form.setValidoAte("20/01/2027");

        CupomInDto dto = form.toInDto(null);

        assertThat(dto.validoDe()).isNull();
        assertThat(dto.validoAte()).isNull();
    }

    @Test
    void copiaOsDadosEOsGrupos() {
        CupomWebForm form = form();
        form.setGrupos(new ArrayList<>(List.of(grupo(condicao("PEDIDO_SUBTOTAL", "MAIOR_OU_IGUAL", "100")),
                grupo(condicao("CLIENTE_PEDIDOS_ANTERIORES", "IGUAL", "0")))));

        CupomInDto dto = form.toInDto(null);

        assertThat(dto.codigo()).isEqualTo("natal");
        assertThat(dto.alvo()).isEqualTo("ITENS");
        assertThat(dto.tipoDesconto()).isEqualTo("PERCENTUAL");
        assertThat(dto.valor()).isEqualByComparingTo("15");
        assertThat(dto.limiteUsos()).isEqualTo(100);
        assertThat(dto.limiteUsosPorCliente()).isEqualTo(1);
        assertThat(dto.grupos()).hasSize(2);
        assertThat(dto.grupos().get(1).condicoes()).containsExactly(new CondicaoDto("CLIENTE_PEDIDOS_ANTERIORES", "IGUAL", "0"));
    }

    @Test
    void linhasEmBrancoEGruposVaziosSaoIgnorados() {
        CupomWebForm form = form();
        List<CupomWebForm.GrupoForm> grupos = new ArrayList<>();
        grupos.add(grupo(condicao("", "", " "), null, condicao("PEDIDO_UF_ENTREGA", "IGUAL", "SP")));
        grupos.add(null);
        grupos.add(grupo(condicao(null, null, null)));
        form.setGrupos(grupos);

        CupomInDto dto = form.toInDto(null);

        assertThat(dto.grupos()).hasSize(1);
        assertThat(dto.grupos().get(0).condicoes()).containsExactly(new CondicaoDto("PEDIDO_UF_ENTREGA", "IGUAL", "SP"));
    }

    @Test
    void condicaoIncompletaVaiParaODominioRecusar() {
        CupomWebForm form = form();
        form.setGrupos(new ArrayList<>(List.of(grupo(condicao("PEDIDO_SUBTOTAL", "", "")))));

        assertThat(form.toInDto(null).grupos().get(0).condicoes())
                .containsExactly(new CondicaoDto("PEDIDO_SUBTOTAL", "", ""));
    }

    @Test
    void cupomUsadoMantemODescontoEAsCondicoesGravadas() {
        CupomWebForm form = form();
        form.setId(4L);
        form.setGrupos(new ArrayList<>());

        CupomInDto dto = form.toInDto(usado());

        assertThat(dto.codigo()).isEqualTo("ANTIGO");
        assertThat(dto.alvo()).isEqualTo("FRETE");
        assertThat(dto.tipoDesconto()).isEqualTo("VALOR_FIXO");
        assertThat(dto.valor()).isEqualByComparingTo("12.00");
        assertThat(dto.valorMaximoDesconto()).isNull();
        assertThat(dto.validoDe()).isEqualTo(Instant.parse("2026-11-01T03:00:00Z"));
        assertThat(dto.grupos()).hasSize(1);
        assertThat(dto.grupos().get(0).condicoes()).containsExactly(new CondicaoDto("PEDIDO_UF_ENTREGA", "IGUAL", "SP"));
        // editáveis vêm do formulário
        assertThat(dto.descricao()).isEqualTo("Natal");
        assertThat(dto.validoAte()).isEqualTo(Instant.parse("2027-01-20T03:00:00Z"));
        assertThat(dto.limiteUsos()).isEqualTo(100);
        assertThat(dto.limiteUsosPorCliente()).isEqualTo(1);
    }

    @Test
    void cupomSemUsoUsaTudoDoFormulario() {
        CupomOutDto semUso = new CupomOutDto(4L, "ANTIGO", null, "FRETE", "VALOR_FIXO", BigDecimal.ONE, null,
                Instant.EPOCH, Instant.EPOCH, null, 0, null, true, false, Instant.EPOCH, List.of());

        assertThat(form().toInDto(semUso).codigo()).isEqualTo("natal");
    }

    @Test
    void doCupomGravadoMontaOFormularioComAsDatasEmSaoPaulo() {
        CupomWebForm form = CupomWebForm.fromOutDto(usado());

        assertThat(form.getId()).isEqualTo(4L);
        assertThat(form.getCodigo()).isEqualTo("ANTIGO");
        assertThat(form.getValidoDe()).isEqualTo("2026-11-01T00:00");
        assertThat(form.getValidoAte()).isEqualTo("2026-12-01T00:00");
        assertThat(form.isUsado()).isTrue();
        assertThat(form.getUsos()).isEqualTo(3);
        assertThat(form.isAtivo()).isTrue();
        assertThat(form.getGrupos()).hasSize(1);
        assertThat(form.getGrupos().get(0).getCondicoes().get(0).getValor()).isEqualTo("SP");
    }

    @Test
    void formularioNovoComecaSemGruposEAtivo() {
        CupomWebForm form = new CupomWebForm();

        assertThat(form.getGrupos()).isEmpty();
        assertThat(form.isUsado()).isFalse();
    }
}
