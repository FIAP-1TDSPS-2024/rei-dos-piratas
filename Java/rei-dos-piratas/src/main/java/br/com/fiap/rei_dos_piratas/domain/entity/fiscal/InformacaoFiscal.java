package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Perfil fiscal reutilizado pelos produtos (N produtos : 1 perfil). Reúne os códigos que a nota fiscal
 * precisa; no Simples Nacional o imposto não é calculado por nota, só classificado.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InformacaoFiscal {

    /** CSOSN da operação imune (livros, jornais e periódicos: art. 150, VI, "d" da Constituição). */
    private static final long CSOSN_IMUNE = 300L;
    private static final java.util.Set<String> POSICOES_IMUNES = java.util.Set.of("4901", "4902", "4903");

    private Long id;

    @NotBlank(message = "O nome do perfil fiscal é obrigatório")
    @Size(max = 100, message = "O nome do perfil fiscal deve ter até 100 caracteres")
    private String nome;

    @Size(max = 500, message = "A descrição do perfil fiscal deve ter até 500 caracteres")
    private String descricao;

    @NotNull(message = "O NCM é obrigatório")
    private Ncm ncm;

    @NotNull(message = "A origem da mercadoria é obrigatória")
    private OrigemMercadoria origem;

    @NotNull(message = "O CFOP de venda no mesmo estado é obrigatório")
    private Cfop cfopEstadual;

    @NotNull(message = "O CFOP de venda para outros estados é obrigatório")
    private Cfop cfopInterestadual;

    @NotNull(message = "O CSOSN é obrigatório")
    private Csosn csosn;

    @NotNull(message = "A unidade comercial é obrigatória")
    private UnidadeComercial unidade;

    @NotNull(message = "O CST de PIS é obrigatório")
    private CstPisCofins cstPis;

    @NotNull(message = "O CST de COFINS é obrigatório")
    private CstPisCofins cstCofins;

    /** Só para produto com substituição tributária. */
    private Cest cest;

    @AssertTrue(message = "O CFOP de venda no mesmo estado deve começar com 5")
    public boolean isCfopEstadualDeSaidaNoEstado() {
        return cfopEstadual == null || cfopEstadual.codigo().startsWith("5");
    }

    @AssertTrue(message = "O CFOP de venda para outros estados deve começar com 6")
    public boolean isCfopInterestadualDeSaidaParaOutroEstado() {
        return cfopInterestadual == null || cfopInterestadual.codigo().startsWith("6");
    }

    @AssertTrue(message = "O CSOSN 300 (imune) só vale para livros, jornais e periódicos (NCM 4901, 4902 ou 4903)")
    public boolean isImunidadeSoParaLivros() {
        if (csosn == null || ncm == null || csosn.id() != CSOSN_IMUNE) {
            return true;
        }
        String posicao = ncm.codigo().substring(0, 4);
        return POSICOES_IMUNES.contains(posicao);
    }
}
