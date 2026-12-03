package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import lombok.Getter;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Login externo que ainda nao virou sessao: falta completar o cadastro ou confirmar o vinculo com a senha.
 * Nenhum Cliente existe enquanto ele estiver pendente. Guarda so o hash do token entregue ao navegador;
 * e de uso unico (o servico apaga ao concluir) e vale por {@link #VALIDADE}.
 */
@Getter
public class LoginExternoPendente {
    public static final Duration VALIDADE = Duration.ofMinutes(30);

    private final UUID id;
    private final EtapaLoginExterno etapa;
    private final IdentidadeExterna identidade;
    private final String tokenHash;
    private final Instant criadoEm;
    private final Instant expiraEm;

    public LoginExternoPendente(UUID id, EtapaLoginExterno etapa, IdentidadeExterna identidade,
                                String tokenHash, Instant criadoEm, Instant expiraEm) {
        this.id = id;
        this.etapa = etapa;
        this.identidade = identidade;
        this.tokenHash = tokenHash;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
    }

    public static LoginExternoPendente iniciar(EtapaLoginExterno etapa, IdentidadeExterna identidade,
                                               String tokenHash, Instant agora) {
        return new LoginExternoPendente(UUID.randomUUID(), etapa, identidade, tokenHash, agora, agora.plus(VALIDADE));
    }

    public void exigirValido(EtapaLoginExterno etapaEsperada, Instant agora) {
        if (etapa != etapaEsperada || !agora.isBefore(expiraEm)) {
            throw new LoginExternoPendenteInvalidoException();
        }
    }

    @Override
    public String toString() {
        return "LoginExternoPendente[id=" + id + ", etapa=" + etapa + ", expiraEm=" + expiraEm + "]";
    }
}
