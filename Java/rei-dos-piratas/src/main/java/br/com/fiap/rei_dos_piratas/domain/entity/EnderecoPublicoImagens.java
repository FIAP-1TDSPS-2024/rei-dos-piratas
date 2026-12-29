package br.com.fiap.rei_dos_piratas.domain.entity;

/**
 * Endereço público das imagens de produto (CloudFront ou o próprio bucket). A URL é o endereço base mais a chave:
 * trocar de endereço não muda o que está gravado no produto.
 */
public record EnderecoPublicoImagens(String urlBase) {

    public EnderecoPublicoImagens {
        urlBase = urlBase == null ? "" : urlBase.trim().replaceAll("/+$", "");
        if (!urlBase.isEmpty() && !urlBase.startsWith("https://") && !urlBase.startsWith("http://")) {
            throw new IllegalArgumentException("O endereço das imagens (IMAGENS_URL_BASE) deve começar com https://");
        }
    }

    /** Nulo se o endereço não foi configurado. */
    public String url(String chave) {
        return urlBase.isEmpty() ? null : urlBase + "/" + chave;
    }
}
