package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.email;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.gateway.RenderizadorEmail;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;
import java.util.Map;

/** Modelos HTML dos e-mails (Thymeleaf, CSS embutido nas tags). "urlLoja" vai para todo modelo. */
public class RenderizadorEmailThymeleaf implements RenderizadorEmail {

    private static final Locale LOCALE = Locale.forLanguageTag("pt-BR");

    private final ITemplateEngine templateEngine;
    private final String urlLoja;

    public RenderizadorEmailThymeleaf(ITemplateEngine templateEngine, String urlLoja) {
        this.templateEngine = templateEngine;
        this.urlLoja = urlLoja;
    }

    /** Modelo em templates/email/&lt;tipo-em-minusculas-com-hifen&gt;.html (ex.: CONFIRMACAO_PEDIDO → confirmacao-pedido). */
    @Override
    public String renderizar(TipoEmailEnum tipo, Map<String, Object> variaveis) {
        Context contexto = new Context(LOCALE);
        contexto.setVariables(variaveis);
        contexto.setVariable("urlLoja", urlLoja);
        return templateEngine.process(modelo(tipo), contexto);
    }

    static String modelo(TipoEmailEnum tipo) {
        return "email/" + tipo.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
