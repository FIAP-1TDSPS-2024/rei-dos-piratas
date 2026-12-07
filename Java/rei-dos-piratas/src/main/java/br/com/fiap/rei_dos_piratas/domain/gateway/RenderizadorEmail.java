package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;

import java.util.Map;

/** Monta o HTML do e-mail a partir do modelo do tipo e das variaveis. */
public interface RenderizadorEmail {

    String renderizar(TipoEmailEnum tipo, Map<String, Object> variaveis);
}
