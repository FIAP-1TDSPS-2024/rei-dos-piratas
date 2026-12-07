package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import org.hibernate.validator.constraints.Length;

import java.time.LocalDateTime;

/**
 * E-mail enviado (ou a enviar) a um cliente ou funcionario. Guarda o endereco usado no envio, porque o usuario
 * pode trocar de e-mail depois. O pedido e outro agregado: fica so o id.
 */
@Getter
public class Email {

    private Long id;

    @NotNull(message = "O destinatário do e-mail é obrigatório")
    private final Usuario destinatario;

    @NotBlank(message = "O endereço de destino do e-mail é obrigatório")
    @jakarta.validation.constraints.Email(message = "O endereço de destino do e-mail é inválido")
    @Length(max = 255, message = "O endereço de destino do e-mail deve ter até 255 caracteres")
    private final String enderecoDestino;

    @NotNull(message = "O tipo do e-mail é obrigatório")
    private final TipoEmailEnum tipo;

    @NotBlank(message = "O assunto do e-mail é obrigatório")
    @Length(max = 150, message = "O assunto do e-mail deve ter até 150 caracteres")
    private final String assunto;

    @NotBlank(message = "O texto do e-mail é obrigatório")
    private final String texto;

    private final boolean anexo;

    private final Long pedidoId;

    private LocalDateTime dataEnvio;

    public Email(Long id, Usuario destinatario, String enderecoDestino, TipoEmailEnum tipo, String assunto,
                 String texto, boolean anexo, Long pedidoId, LocalDateTime dataEnvio) {
        this.id = id;
        this.destinatario = destinatario;
        this.enderecoDestino = enderecoDestino;
        this.tipo = tipo;
        this.assunto = assunto;
        this.texto = texto;
        this.anexo = anexo;
        this.pedidoId = pedidoId;
        this.dataEnvio = dataEnvio;
    }

    /** E-mail ainda nao enviado, para o endereco atual do destinatario. */
    public static Email novo(Usuario destinatario, TipoEmailEnum tipo, String assunto, String texto,
                             boolean anexo, Long pedidoId) {
        String endereco = destinatario == null ? null : destinatario.getEmail();
        return new Email(null, destinatario, endereco, tipo, assunto, texto, anexo, pedidoId, null);
    }

    public boolean foiEnviado() {
        return dataEnvio != null;
    }

    public void registrarEnvio(LocalDateTime dataEnvio) {
        if (dataEnvio == null) {
            throw new RegraDeNegocioException("A data de envio do e-mail é obrigatória");
        }
        if (foiEnviado()) {
            throw new RegraDeNegocioException("O e-mail já foi enviado");
        }
        this.dataEnvio = dataEnvio;
    }
}
