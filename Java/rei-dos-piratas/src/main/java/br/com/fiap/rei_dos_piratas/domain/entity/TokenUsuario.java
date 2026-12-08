package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import lombok.Getter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Token de uso unico enviado ao cliente por e-mail (ex.: confirmacao do e-mail). Guarda so o hash SHA-256
 * do segredo; o segredo vai no link. Vale por {@link FinalidadeToken#validade()} e e marcado como usado
 * ao ser aceito ou quando um token mais novo da mesma finalidade e emitido.
 */
@Getter
public class TokenUsuario {
    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final int BYTES_SEGREDO = 32;

    private final Long id;
    private final Long clienteId;
    private final FinalidadeToken finalidade;
    private final String tokenHash;
    private final Instant criadoEm;
    private final Instant expiraEm;
    private Instant usadoEm;

    public TokenUsuario(Long id, Long clienteId, FinalidadeToken finalidade, String tokenHash,
                        Instant criadoEm, Instant expiraEm, Instant usadoEm) {
        this.id = id;
        this.clienteId = clienteId;
        this.finalidade = finalidade;
        this.tokenHash = tokenHash;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
        this.usadoEm = usadoEm;
    }

    public static TokenEmitido emitir(Long clienteId, FinalidadeToken finalidade, Instant agora) {
        byte[] bytes = new byte[BYTES_SEGREDO];
        ALEATORIO.nextBytes(bytes);
        String segredo = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TokenUsuario token = new TokenUsuario(null, clienteId, finalidade, hash(segredo), agora,
                agora.plus(finalidade.validade()), null);
        return new TokenEmitido(token, segredo);
    }

    public static String hash(String segredo) {
        if (segredo == null || segredo.isBlank()) {
            throw new TokenInvalidoException();
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(segredo.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponivel na JVM", e);
        }
    }

    /** Aceita o token uma unica vez, antes de vencer. */
    public void usar(Instant agora) {
        if (usadoEm != null || !agora.isBefore(expiraEm)) {
            throw new TokenInvalidoException();
        }
        usadoEm = agora;
    }

    /** Tira de uso um token ainda nao usado (ex.: foi emitido outro). */
    public void invalidar(Instant agora) {
        if (usadoEm == null) {
            usadoEm = agora;
        }
    }

    public boolean emitidoHaMenosDe(Duration intervalo, Instant agora) {
        return agora.isBefore(criadoEm.plus(intervalo));
    }

    @Override
    public String toString() {
        return "TokenUsuario[id=" + id + ", clienteId=" + clienteId + ", finalidade=" + finalidade
                + ", expiraEm=" + expiraEm + ", usado=" + (usadoEm != null) + "]";
    }
}
