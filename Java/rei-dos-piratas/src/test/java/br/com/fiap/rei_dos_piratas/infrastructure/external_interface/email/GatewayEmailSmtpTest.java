package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.email;

import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.gateway.AnexoEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GatewayEmailSmtpTest {

    private static final String HTML = "<html><body><h1>Pedido nº 10 confirmado</h1></body></html>";

    private JavaMailSender mailSender;
    private GatewayEmailSmtp gateway;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
        gateway = new GatewayEmailSmtp(mailSender, "loja@rei-dos-piratas.test", "Rei dos Piratas");
    }

    /** Mensagem entregue ao JavaMailSender, com os cabeçalhos atualizados como no envio real. */
    private MimeMessage enviada() throws Exception {
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensagem = captor.getValue();
        mensagem.saveChanges();
        return mensagem;
    }

    /** Partes folha da mensagem (corpo e anexos), percorrendo os multipart aninhados. */
    private List<Part> folhas(Part parte) throws Exception {
        List<Part> folhas = new ArrayList<>();
        if (parte.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart filha = multipart.getBodyPart(i);
                folhas.addAll(folhas(filha));
            }
        } else {
            folhas.add(parte);
        }
        return folhas;
    }

    private List<Part> anexos(MimeMessage mensagem) throws Exception {
        List<Part> anexos = new ArrayList<>();
        for (Part parte : folhas(mensagem)) {
            if (Part.ATTACHMENT.equalsIgnoreCase(parte.getDisposition())) {
                anexos.add(parte);
            }
        }
        return anexos;
    }

    private String html(MimeMessage mensagem) throws Exception {
        for (Part parte : folhas(mensagem)) {
            if (parte.isMimeType("text/html")) {
                return (String) parte.getContent();
            }
        }
        return null;
    }

    @Test
    void enviaHtmlComRemetenteDestinoEAssunto() throws Exception {
        gateway.enviar(new MensagemEmail("luffy@exemplo.com", "Pedido nº 10 confirmado", HTML, List.of()));

        MimeMessage mensagem = enviada();
        InternetAddress de = (InternetAddress) mensagem.getFrom()[0];
        assertThat(de.getAddress()).isEqualTo("loja@rei-dos-piratas.test");
        assertThat(de.getPersonal()).isEqualTo("Rei dos Piratas");
        assertThat(mensagem.getAllRecipients()).extracting(Object::toString).containsExactly("luffy@exemplo.com");
        assertThat(mensagem.getSubject()).isEqualTo("Pedido nº 10 confirmado");
        assertThat(html(mensagem)).isEqualTo(HTML);
        assertThat(anexos(mensagem)).isEmpty();
    }

    @Test
    void incluiOsAnexosComNomeETipo() throws Exception {
        byte[] pdf = "%PDF-1.4 danfe".getBytes();
        gateway.enviar(new MensagemEmail("luffy@exemplo.com", "Sua nota fiscal", HTML,
                List.of(new AnexoEmail("danfe-10.pdf", "application/pdf", pdf))));

        List<Part> anexos = anexos(enviada());
        assertThat(anexos).hasSize(1);
        Part danfe = anexos.get(0);
        assertThat(danfe.getFileName()).isEqualTo("danfe-10.pdf");
        assertThat(danfe.isMimeType("application/pdf")).isTrue();
        try (InputStream conteudo = danfe.getInputStream()) {
            assertThat(conteudo.readAllBytes()).isEqualTo(pdf);
        }
    }

    @Test
    void falhaDoServidorSmtpViraEnvioEmailException() {
        doThrow(new MailSendException("535 Authentication failed")).when(mailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() -> gateway.enviar(new MensagemEmail("luffy@exemplo.com", "Assunto", HTML, List.of())))
                .isInstanceOf(EnvioEmailException.class)
                .hasMessageNotContaining("luffy@exemplo.com");
    }

    @Test
    void enderecoInvalidoViraEnvioEmailException() {
        assertThatThrownBy(() -> gateway.enviar(new MensagemEmail("luffy @exemplo com", "Assunto", HTML, List.of())))
                .isInstanceOf(EnvioEmailException.class);
    }
}
