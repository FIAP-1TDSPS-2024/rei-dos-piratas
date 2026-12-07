package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.gateway.AnexoEmail;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pedido de envio de um e-mail a partir do modelo do tipo. As variaveis sao as do modelo
 * (ver o comentario no topo de cada arquivo em templates/email/); "nome" e preenchido pelo servico.
 */
public record SolicitacaoEmail(Usuario destinatario,
                               TipoEmailEnum tipo,
                               String assunto,
                               Map<String, Object> variaveis,
                               Long pedidoId,
                               List<AnexoEmail> anexos) {

    public SolicitacaoEmail {
        variaveis = variaveis == null ? Map.of() : Collections.unmodifiableMap(new HashMap<>(variaveis));
        anexos = anexos == null ? List.of() : List.copyOf(anexos);
    }

    public SolicitacaoEmail(Usuario destinatario, TipoEmailEnum tipo, String assunto, Map<String, Object> variaveis) {
        this(destinatario, tipo, assunto, variaveis, null, List.of());
    }

    /** Variaveis e anexos podem ter dados pessoais: ficam fora do toString. */
    @Override
    public String toString() {
        return "SolicitacaoEmail[tipo=" + tipo + ", pedidoId=" + pedidoId + ", anexos=" + anexos.size() + "]";
    }
}
