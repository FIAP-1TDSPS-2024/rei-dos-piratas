package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EmailNaoConfirmadoException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClienteConfirmacaoEmailTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T13:00:00Z");

    private Cliente novoCliente() {
        return new Cliente("cliente", "Cliente Teste", "cliente@email.test", "senha-forte",
                LocalDate.of(1990, 1, 1), SexoEnum.F, "52998224725", "11987654321");
    }

    @Test
    void clienteNovoNasceComEmailNaoConfirmado() {
        Cliente cliente = novoCliente();

        assertThat(cliente.emailConfirmado()).isFalse();
        assertThat(cliente.getEmailConfirmadoEm()).isNull();
    }

    @Test
    void confirmarEmailRegistraOInstante() {
        Cliente cliente = novoCliente();

        cliente.confirmarEmail(AGORA);

        assertThat(cliente.emailConfirmado()).isTrue();
        assertThat(cliente.getEmailConfirmadoEm()).isEqualTo(AGORA);
    }

    @Test
    void segundaConfirmacaoMantemOPrimeiroInstante() {
        Cliente cliente = novoCliente();
        cliente.confirmarEmail(AGORA);

        cliente.confirmarEmail(AGORA.plusSeconds(3600));

        assertThat(cliente.getEmailConfirmadoEm()).isEqualTo(AGORA);
    }

    @Test
    void exigirEmailConfirmadoRecusaClientePendente() {
        Cliente cliente = novoCliente();

        assertThatThrownBy(cliente::exigirEmailConfirmado).isInstanceOf(EmailNaoConfirmadoException.class);
    }

    @Test
    void exigirEmailConfirmadoAceitaClienteConfirmado() {
        Cliente cliente = novoCliente();
        cliente.confirmarEmail(AGORA);

        assertThatCode(cliente::exigirEmailConfirmado).doesNotThrowAnyException();
    }

    @Test
    void confirmarNaoReativaContaExcluida() {
        Cliente cliente = novoCliente();
        cliente.setUsuarioAtivo(false);

        cliente.confirmarEmail(AGORA);

        assertThatThrownBy(cliente::validarAcesso).isInstanceOf(CredenciaisInvalidasException.class);
    }

    @Test
    void funcionarioNaoPrecisaConfirmarEmail() {
        Funcionario funcionario = new Funcionario();

        assertThatCode(funcionario::exigirEmailConfirmado).doesNotThrowAnyException();
    }
}
