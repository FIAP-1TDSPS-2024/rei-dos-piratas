package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Criação das regras: o que é recusado antes de o cupom ser gravado. */
class RegraCupomTest {

    @Test
    void exigeCampoEOperador() {
        assertThatThrownBy(() -> RegraCupom.comValor(null, IGUAL, "1"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A condição precisa de campo e operador.");
        assertThatThrownBy(() -> RegraCupom.comValor(PEDIDO_SUBTOTAL, null, "1"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A condição precisa de campo e operador.");
    }

    @Test
    void recusaOperadorDeOrdemEmCampoDeTexto() {
        assertThatThrownBy(() -> RegraCupom.comValor(PRODUTO_AUTOR, MAIOR, "Oda"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O operador MAIOR não vale para o campo PRODUTO_AUTOR.");
    }

    @Test
    void recusaContemEmCampoNumerico() {
        assertThatThrownBy(() -> RegraCupom.comValor(PRODUTO_PRECO, CONTEM, "10"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O operador CONTEM não vale para o campo PRODUTO_PRECO.");
    }

    @Test
    void recusaNumeroInvalido() {
        assertThatThrownBy(() -> RegraCupom.comValor(PEDIDO_SUBTOTAL, MAIOR, "dez"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor \"dez\" não é válido para o campo PEDIDO_SUBTOTAL.");
    }

    @Test
    void recusaDataForaDoFormatoIso() {
        assertThatThrownBy(() -> RegraCupom.comValor(CLIENTE_DATA_CADASTRO, MAIOR, "16/12/2026"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor \"16/12/2026\" não é válido para o campo CLIENTE_DATA_CADASTRO.");
    }

    @Test
    void recusaValorQueNaoExisteNoEnum() {
        assertThatThrownBy(() -> RegraCupom.comValor(PRODUTO_CATEGORIA, IGUAL, "QUADRINHO"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor \"QUADRINHO\" não é válido para o campo PRODUTO_CATEGORIA.");
    }

    @Test
    void recusaBooleanoQueNaoETrueNemFalse() {
        assertThatThrownBy(() -> RegraCupom.comValor(CLIENTE_EMAIL_CONFIRMADO, IGUAL, "sim"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor \"sim\" não é válido para o campo CLIENTE_EMAIL_CONFIRMADO.");
    }

    @Test
    void recusaValorVazio() {
        assertThatThrownBy(() -> RegraCupom.comValor(PEDIDO_UF_ENTREGA, IGUAL, "  "))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe o valor da condição.");
    }

    @Test
    void recusaValorMaiorQue500Caracteres() {
        assertThatThrownBy(() -> RegraCupom.comValor(PRODUTO_AUTOR, IGUAL, "a".repeat(501)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor da condição deve ter até 500 caracteres.");
    }

    @Test
    void entreExigeDoisValores() {
        assertThatThrownBy(() -> RegraCupom.comValor(PEDIDO_SUBTOTAL, ENTRE, "100"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O operador ENTRE exige dois valores: mínimo;máximo.");
    }

    @Test
    void entreExigeMinimoMenorOuIgualAoMaximo() {
        assertThatThrownBy(() -> RegraCupom.comValor(PEDIDO_SUBTOTAL, ENTRE, "200;100"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("No operador ENTRE o mínimo não pode passar do máximo.");
    }

    @Test
    void listaRecusaItemVazio() {
        assertThatThrownBy(() -> RegraCupom.comValor(PRODUTO_CATEGORIA, EM_LISTA, "ACAO;;DRAMA"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor \"\" não é válido para o campo PRODUTO_CATEGORIA.");
    }

    @Test
    void listaAceitaEspacosEntreOsValores() {
        assertThatCode(() -> RegraCupom.comValor(PRODUTO_CATEGORIA, EM_LISTA, "ACAO; DRAMA"))
                .doesNotThrowAnyException();
    }

    @Test
    void textoComPontoEVirgulaNaoEListaNoIgual() {
        assertThatCode(() -> RegraCupom.comValor(PRODUTO_AUTOR, IGUAL, "Oda; Eiichiro"))
                .doesNotThrowAnyException();
    }

    @Test
    void recusaSemValor() {
        assertThatThrownBy(() -> new RegraCupom(null, PRODUTO_PRECO, MENOR, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe o valor da condição.");
    }

    @Test
    void regraEPorItemQuandoOCampoEDeProduto() {
        assertThat(RegraCupom.comValor(PRODUTO_CATEGORIA, IGUAL, "ACAO").porItem()).isTrue();
        assertThat(RegraCupom.comValor(PRODUTO_EM_PROMOCAO, IGUAL, "true").porItem()).isTrue();
        assertThat(RegraCupom.comValor(PEDIDO_SUBTOTAL, MAIOR, "100").porItem()).isFalse();
        assertThat(RegraCupom.comValor(CLIENTE_ANIVERSARIANTE_DO_MES, IGUAL, "true").porItem()).isFalse();
    }
}
