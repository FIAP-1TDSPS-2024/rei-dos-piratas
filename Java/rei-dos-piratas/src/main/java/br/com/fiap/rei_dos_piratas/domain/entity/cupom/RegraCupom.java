package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import lombok.AccessLevel;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * Uma condição do cupom: {@code campo operador valor}. As inconsistências são recusadas na criação com
 * {@code RegraDeNegocioException}.
 * <p>
 * O valor é guardado como texto e lido pelo tipo do campo: lista separada por {@code ;} em {@code EM_LISTA} e
 * {@code FORA_DA_LISTA}, {@code mínimo;máximo} em {@code ENTRE}. Campo sem valor (ex.: produto sem preço original)
 * nunca satisfaz a regra. Comparações entre dois dados (ex.: preço abaixo do original) viram campos derivados no
 * catálogo, não comparação entre campos.
 */
@Getter
public class RegraCupom {
    public static final int TAMANHO_MAXIMO_VALOR = 500;

    private final Long id;
    private final CampoRegraCupom campo;
    private final OperadorRegraCupom operador;
    private final String valor;
    @Getter(AccessLevel.NONE)
    private final List<Object> valores;

    public RegraCupom(Long id, CampoRegraCupom campo, OperadorRegraCupom operador, String valor) {
        if (campo == null || operador == null) {
            throw new RegraDeNegocioException("A condição precisa de campo e operador.");
        }
        if (valor == null || valor.isBlank()) {
            throw new RegraDeNegocioException("Informe o valor da condição.");
        }
        if (!operador.aceita(campo.tipoDado())) {
            throw new RegraDeNegocioException("O operador " + operador + " não vale para o campo " + campo + ".");
        }
        this.id = id;
        this.campo = campo;
        this.operador = operador;
        this.valor = valor.trim();
        this.valores = lerValores(this.valor);
    }

    public static RegraCupom comValor(CampoRegraCupom campo, OperadorRegraCupom operador, String valor) {
        return new RegraCupom(null, campo, operador, valor);
    }

    private List<Object> lerValores(String texto) {
        if (texto.length() > TAMANHO_MAXIMO_VALOR) {
            throw new RegraDeNegocioException("O valor da condição deve ter até " + TAMANHO_MAXIMO_VALOR
                    + " caracteres.");
        }
        List<String> partes = operador.aridade() == OperadorRegraCupom.Aridade.UM
                ? List.of(texto)
                : List.of(texto.split(OperadorRegraCupom.SEPARADOR, -1));
        if (operador.aridade() == OperadorRegraCupom.Aridade.DOIS && partes.size() != 2) {
            throw new RegraDeNegocioException("O operador " + operador + " exige dois valores: mínimo;máximo.");
        }
        List<Object> convertidos = new ArrayList<>();
        for (String parte : partes) {
            Object convertido = campo.tipoDado().converter(parte, campo.tipoEnum());
            if (convertido == null) {
                throw new RegraDeNegocioException("O valor \"" + parte.trim() + "\" não é válido para o campo "
                        + campo + ".");
            }
            convertidos.add(convertido);
        }
        if (operador.aridade() == OperadorRegraCupom.Aridade.DOIS
                && campo.tipoDado().comparar(convertidos.get(0), convertidos.get(1)) > 0) {
            throw new RegraDeNegocioException("No operador " + operador + " o mínimo não pode passar do máximo.");
        }
        return List.copyOf(convertidos);
    }

    /** Códigos de gênero citados na regra (vazio nos outros campos). */
    public List<String> codigosDeGenero() {
        return campo.tipoDado() == TipoDadoRegraCupom.GENERO ? valores.stream().map(Object::toString).toList() : List.of();
    }

    /** Se a regra é avaliada item a item (campo de produto). */
    public boolean porItem() {
        return campo.entidade() == EntidadeRegraCupom.PRODUTO;
    }

    /** {@code item} só é usado nas regras {@linkplain #porItem() por item}. */
    public boolean avaliar(ContextoCupom contexto, ItemProdutoPedido item) {
        return operador.aplicar(campo.tipoDado(), campo.ler(contexto, item), valores);
    }

    @Override
    public String toString() {
        return "RegraCupom[id=" + id + ", " + campo + " " + operador + " \"" + valor + "\"]";
    }
}
