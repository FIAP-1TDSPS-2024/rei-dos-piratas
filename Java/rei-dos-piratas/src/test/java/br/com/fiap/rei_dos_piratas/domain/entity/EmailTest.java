package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTest {

    private static final LocalDateTime ENVIO = LocalDateTime.of(2026, 12, 7, 10, 30);

    private Funcionario funcionario() {
        return new Funcionario("nami", 3L, "Nami Navegadora", "Nami@Exemplo.com", "senha-forte",
                true, LocalDate.of(2026, 1, 1), null, null, BigDecimal.TEN);
    }

    private Email novoEmail() {
        return Email.novo(funcionario(), TipoEmailEnum.CONFIRMACAO_PEDIDO, "Pedido 10 confirmado",
                "Seu pedido foi confirmado.", false, 10L);
    }

    @Test
    void emailNovoUsaOEnderecoAtualDoDestinatario() {
        Email email = novoEmail();

        assertThat(email.getEnderecoDestino()).isEqualTo("nami@exemplo.com");
        assertThat(email.getDestinatario().getId()).isEqualTo(3L);
        assertThat(email.getPedidoId()).isEqualTo(10L);
    }

    @Test
    void emailNovoAindaNaoFoiEnviado() {
        Email email = novoEmail();

        assertThat(email.getId()).isNull();
        assertThat(email.getDataEnvio()).isNull();
        assertThat(email.foiEnviado()).isFalse();
    }

    @Test
    void emailNovoSemDestinatarioNaoTemEndereco() {
        Email email = Email.novo(null, TipoEmailEnum.CONFIRMACAO_EMAIL, "Confirme seu e-mail", "Clique no link", false, null);

        assertThat(email.getEnderecoDestino()).isNull();
    }

    @Test
    void registrarEnvioGravaADataDoEnvio() {
        Email email = novoEmail();

        email.registrarEnvio(ENVIO);

        assertThat(email.getDataEnvio()).isEqualTo(ENVIO);
        assertThat(email.foiEnviado()).isTrue();
    }

    @Test
    void emailJaEnviadoNaoPodeSerRegistradoComoEnviadoDeNovo() {
        Email email = novoEmail();
        email.registrarEnvio(ENVIO);

        assertThatThrownBy(() -> email.registrarEnvio(ENVIO.plusMinutes(5)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(email.getDataEnvio()).isEqualTo(ENVIO);
    }

    @Test
    void envioExigeAData() {
        Email email = novoEmail();

        assertThatThrownBy(() -> email.registrarEnvio(null))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(email.foiEnviado()).isFalse();
    }
}
