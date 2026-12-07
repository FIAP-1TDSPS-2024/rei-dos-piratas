package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

/** Arquivo anexado a um e-mail (ex.: DANFE em PDF). O conteudo nao vai para o banco nem para o log. */
public record AnexoEmail(String nomeArquivo, String tipoConteudo, byte[] conteudo) {

    public AnexoEmail {
        if (nomeArquivo == null || nomeArquivo.isBlank()) {
            throw new RegraDeNegocioException("O nome do anexo é obrigatório");
        }
        if (tipoConteudo == null || tipoConteudo.isBlank()) {
            throw new RegraDeNegocioException("O tipo do anexo é obrigatório");
        }
        if (conteudo == null || conteudo.length == 0) {
            throw new RegraDeNegocioException("O anexo não pode ser vazio");
        }
    }

    @Override
    public String toString() {
        return "AnexoEmail[nomeArquivo=" + nomeArquivo + ", tipoConteudo=" + tipoConteudo
                + ", bytes=" + conteudo.length + "]";
    }
}
