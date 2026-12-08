package br.com.fiap.rei_dos_piratas.domain.entity;

/** Token recem-emitido: o segredo vai so no link do e-mail; o banco guarda o hash. */
public record TokenEmitido(TokenUsuario token, String segredo) {
    @Override
    public String toString() {
        return "TokenEmitido[token=" + token + "]";
    }
}
