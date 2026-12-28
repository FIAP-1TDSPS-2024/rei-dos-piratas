package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

/** Série do mangá (tabela SERIES), que reúne os volumes. É opcional no produto. */
public record Serie(Long id, String nome) {

    /** Id que tira o produto da série. */
    public static final Long SEM_SERIE = 0L;

    private static final int TAMANHO_MAXIMO = 100;

    public static Serie nova(String nome) {
        return new Serie(null, nomeValido(nome));
    }

    /** Só o id, como chega da API ou do formulário: o serviço troca pela série cadastrada. */
    public static Serie comId(Long id) {
        return new Serie(id, null);
    }

    public static RegraDeNegocioException inexistente() {
        return new RegraDeNegocioException("A série informada não existe. Escolha uma série cadastrada.");
    }

    public Serie renomear(String nome) {
        return new Serie(id, nomeValido(nome));
    }

    /** O mesmo nome, sem diferenciar acento e maiúscula. */
    public boolean equivale(Serie outra) {
        return nomeBusca().equals(outra.nomeBusca());
    }

    public String nomeBusca() {
        return TextoBusca.normalizar(nome);
    }

    private static String nomeValido(String nome) {
        String limpo = nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
        if (limpo.length() < 2 || limpo.length() > TAMANHO_MAXIMO) {
            throw new RegraDeNegocioException("O nome da série deve ter entre 2 e " + TAMANHO_MAXIMO + " caracteres.");
        }
        return limpo;
    }
}
