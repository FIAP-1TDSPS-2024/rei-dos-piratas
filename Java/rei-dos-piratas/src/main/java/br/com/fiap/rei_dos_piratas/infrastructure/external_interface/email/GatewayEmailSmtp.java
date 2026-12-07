package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.email;

import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.gateway.AnexoEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

/** Envio por SMTP (spring-boot-starter-mail). Endereco, corpo e anexos nunca vao para o log. */
@Slf4j
public class GatewayEmailSmtp implements GatewayEmail {

    private final JavaMailSender mailSender;
    private final String remetente;
    private final String nomeRemetente;

    public GatewayEmailSmtp(JavaMailSender mailSender, String remetente, String nomeRemetente) {
        this.mailSender = mailSender;
        this.remetente = remetente;
        this.nomeRemetente = nomeRemetente;
    }

    @Override
    public void enviar(MensagemEmail mensagem) {
        try {
            mailSender.send(montar(mensagem));
        } catch (MailException e) {
            log.error("[EMAIL-SMTP] Servidor SMTP recusou ou falhou no envio: {}", e.getClass().getSimpleName());
            throw new EnvioEmailException("Falha ao enviar o e-mail pelo servidor SMTP");
        } catch (MessagingException | UnsupportedEncodingException e) {
            log.error("[EMAIL-SMTP] Mensagem de e-mail inválida: {}", e.getClass().getSimpleName());
            throw new EnvioEmailException("Não foi possível montar o e-mail para envio");
        }
    }

    private MimeMessage montar(MensagemEmail mensagem) throws MessagingException, UnsupportedEncodingException {
        MimeMessage mime = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                StandardCharsets.UTF_8.name());
        helper.setValidateAddresses(true);
        helper.setFrom(remetente, nomeRemetente);
        helper.setTo(mensagem.destino());
        helper.setSubject(mensagem.assunto());
        helper.setText(mensagem.html(), true);
        for (AnexoEmail anexo : mensagem.anexos()) {
            helper.addAttachment(anexo.nomeArquivo(), new ByteArrayResource(anexo.conteudo()), anexo.tipoConteudo());
        }
        return mime;
    }
}
