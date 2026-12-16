package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Formulário do cupom no painel. Datas em {@code yyyy-MM-ddTHH:mm} (campo datetime-local), no fuso da loja. */
@Data
public class CupomWebForm {
    private static final ZoneId FUSO_LOJA = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private Long id;
    private String codigo;
    private String descricao;
    private String alvo;
    private String tipoDesconto;
    private BigDecimal valor;
    private BigDecimal valorMaximoDesconto;
    private String validoDe;
    private String validoAte;
    private Integer limiteUsos;
    private Integer limiteUsosPorCliente;
    private int usos;
    private boolean usado;
    private boolean ativo = true;
    private List<GrupoForm> grupos = new ArrayList<>();

    @Data
    public static class GrupoForm {
        private List<CondicaoForm> condicoes = new ArrayList<>();
    }

    @Data
    public static class CondicaoForm {
        private String campo;
        private String operador;
        private String valor;
    }

    public static CupomWebForm fromOutDto(CupomOutDto cupom) {
        CupomWebForm form = new CupomWebForm();
        form.setId(cupom.id());
        form.setCodigo(cupom.codigo());
        form.setDescricao(cupom.descricao());
        form.setAlvo(cupom.alvo());
        form.setTipoDesconto(cupom.tipoDesconto());
        form.setValor(cupom.valor());
        form.setValorMaximoDesconto(cupom.valorMaximoDesconto());
        form.setValidoDe(paraTexto(cupom.validoDe()));
        form.setValidoAte(paraTexto(cupom.validoAte()));
        form.setLimiteUsos(cupom.limiteUsos());
        form.setLimiteUsosPorCliente(cupom.limiteUsosPorCliente());
        form.setUsos(cupom.usos());
        form.setUsado(cupom.usado());
        form.setAtivo(cupom.ativo());
        for (CupomOutDto.GrupoCondicoesOutDto grupoGravado : cupom.grupos()) {
            GrupoForm grupo = new GrupoForm();
            for (CondicaoDto condicaoGravada : grupoGravado.condicoes()) {
                CondicaoForm condicao = new CondicaoForm();
                condicao.setCampo(condicaoGravada.campo());
                condicao.setOperador(condicaoGravada.operador());
                condicao.setValor(condicaoGravada.valor());
                grupo.getCondicoes().add(condicao);
            }
            form.getGrupos().add(grupo);
        }
        return form;
    }

    /**
     * Linhas de condição em branco e grupos sem condição são ignorados (sobras da tela). Cupom já usado mantém
     * código, desconto, início da validade e condições gravados: a tela só mostra esses dados.
     *
     * @param atual o cupom gravado (edição) ou {@code null} (criação)
     */
    public CupomInDto toInDto(CupomOutDto atual) {
        if (atual != null && atual.usado()) {
            List<GrupoCondicoesDto> gravados = atual.grupos().stream()
                    .map(grupo -> new GrupoCondicoesDto(grupo.condicoes())).toList();
            return new CupomInDto(atual.codigo(), descricao, atual.alvo(), atual.tipoDesconto(), atual.valor(),
                    atual.valorMaximoDesconto(), atual.validoDe(), paraInstante(validoAte), limiteUsos,
                    limiteUsosPorCliente, gravados);
        }
        return new CupomInDto(codigo, descricao, alvo, tipoDesconto, valor, valorMaximoDesconto,
                paraInstante(validoDe), paraInstante(validoAte), limiteUsos, limiteUsosPorCliente, gruposPreenchidos());
    }

    private List<GrupoCondicoesDto> gruposPreenchidos() {
        List<GrupoCondicoesDto> preenchidos = new ArrayList<>();
        for (GrupoForm grupo : grupos == null ? List.<GrupoForm>of() : grupos) {
            if (grupo == null || grupo.getCondicoes() == null) {
                continue;
            }
            List<CondicaoDto> condicoes = grupo.getCondicoes().stream()
                    .filter(c -> c != null && !(vazio(c.getCampo()) && vazio(c.getOperador()) && vazio(c.getValor())))
                    .map(c -> new CondicaoDto(c.getCampo(), c.getOperador(), c.getValor()))
                    .toList();
            if (!condicoes.isEmpty()) {
                preenchidos.add(new GrupoCondicoesDto(condicoes));
            }
        }
        return preenchidos;
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static Instant paraInstante(String texto) {
        if (vazio(texto)) {
            return null;
        }
        try {
            return LocalDateTime.parse(texto.trim()).atZone(FUSO_LOJA).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String paraTexto(Instant instante) {
        return instante == null ? null : FORMATO.format(instante.atZone(FUSO_LOJA));
    }
}
