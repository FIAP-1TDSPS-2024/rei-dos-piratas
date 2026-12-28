package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

import java.util.Locale;

/**
 * Gênero do mangá (tabela GENEROS). O {@code codigo} é a identificação estável usada na API; o {@code nome}
 * é o texto exibido. Um produto tem vários gêneros, e um deles é o principal ({@link Produto#getCategoria()}).
 */
public record Genero(Long id, String codigo, String nome) {

    /** Limite do código gerado (GENEROS.codigo). */
    private static final int TAMANHO_MAXIMO = 50;

    /** Só o código, como chega da API ou do formulário: o serviço troca pelo gênero cadastrado. */
    public static Genero valueOf(String codigo) {
        return new Genero(null, codigo, null);
    }

    /** Gênero a cadastrar; o código sai do nome ("Ficção Científica" → FICCAO_CIENTIFICA) e não muda mais. */
    public static Genero novo(String nome) {
        String limpo = nomeValido(nome);
        String codigo = TextoBusca.normalizar(limpo).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "")
                .toUpperCase(Locale.ROOT);
        if (codigo.isEmpty()) {
            throw new RegraDeNegocioException("O nome do gênero precisa ter letras ou números.");
        }
        return new Genero(null, codigo, limpo);
    }

    public Genero renomear(String nome) {
        return new Genero(id, codigo, nomeValido(nome));
    }

    /** O mesmo código ou o mesmo nome, sem diferenciar acento e maiúscula. */
    public boolean equivale(Genero outro) {
        return codigo.equals(outro.codigo) || TextoBusca.normalizar(nome).equals(TextoBusca.normalizar(outro.nome));
    }

    private static String nomeValido(String nome) {
        String limpo = nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
        if (limpo.length() < 2 || limpo.length() > TAMANHO_MAXIMO) {
            throw new RegraDeNegocioException("O nome do gênero deve ter entre 2 e " + TAMANHO_MAXIMO + " caracteres.");
        }
        return limpo;
    }
}
