package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class NotaFiscalValidacaoTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private NotaFiscal venda() {
        NotaFiscal nota = new NotaFiscal();
        nota.setChaveIdempotencia("nfe-pedido-10");
        nota.setStatus(StatusNotaFiscalEnum.SOLICITADA);
        nota.setDataSolicitacao(LocalDateTime.of(2026, 11, 20, 10, 0));
        return nota;
    }

    private Set<String> camposComErro(NotaFiscal nota) {
        return validator.validate(nota).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void notaDeVendaSolicitadaEhValida() {
        assertThat(validator.validate(venda())).isEmpty();
    }

    @Test
    void chaveDeAcessoPrecisaTer44Digitos() {
        NotaFiscal nota = venda();
        nota.setChaveAcesso("3526054592066100017355004000000820188087331");

        assertThat(camposComErro(nota)).containsExactly("chaveAcesso");
    }

    @Test
    void chaveDeIdempotenciaEhObrigatoria() {
        NotaFiscal nota = venda();
        nota.setChaveIdempotencia(" ");

        assertThat(camposComErro(nota)).containsExactly("chaveIdempotencia");
    }

    @Test
    void chaveDeIdempotenciaTemNoMaximo190Caracteres() {
        NotaFiscal nota = venda();
        nota.setChaveIdempotencia("n".repeat(191));

        assertThat(camposComErro(nota)).containsExactly("chaveIdempotencia");
    }

    @Test
    void statusEhObrigatorio() {
        NotaFiscal nota = venda();
        nota.setStatus(null);

        assertThat(camposComErro(nota)).containsExactly("status");
    }

    @Test
    void dataDeSolicitacaoEhObrigatoria() {
        NotaFiscal nota = venda();
        nota.setDataSolicitacao(null);

        assertThat(camposComErro(nota)).containsExactly("dataSolicitacao");
    }

    @Test
    void notaDeDevolucaoSemNotaOriginalEhInvalida() {
        NotaFiscal nota = venda();
        nota.setDevolucao(true);

        assertThat(camposComErro(nota)).containsExactly("notaOriginalConsistente");
    }

    @Test
    void notaDeVendaComNotaOriginalEhInvalida() {
        NotaFiscal nota = venda();
        nota.setNotaOriginal(venda());

        assertThat(camposComErro(nota)).containsExactly("notaOriginalConsistente");
    }

    @Test
    void motivoDeRejeicaoTemNoMaximo500Caracteres() {
        NotaFiscal nota = venda();
        nota.setMotivoRejeicao("m".repeat(501));

        assertThat(camposComErro(nota)).containsExactly("motivoRejeicao");
    }
}
