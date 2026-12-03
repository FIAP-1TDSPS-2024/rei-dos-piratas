package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.application.service.LoginExternoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.CadastroLoginExternoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.IdentidadeExternaInDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class LoginExternoControllerImplTest {

    private final LoginExternoService service = mock(LoginExternoService.class);
    private final LoginExternoControllerImpl controller = new LoginExternoControllerImpl(service);
    private final Instant expira = Instant.parse("2026-12-10T12:00:00Z");

    private final IdentidadeExternaInDto google = new IdentidadeExternaInDto(ProvedorIdentidade.GOOGLE, "sub-1",
            "luffy@gmail.com", true, "Monkey D. Luffy");

    private AutenticacaoService.Resultado sessaoDeCliente() {
        Cliente cliente = new Cliente(7L, "luffy", "Monkey D. Luffy", "luffy@gmail.com", null, true,
                LocalDate.of(2026, 1, 1), new Perfil(1L, "CLIENT", "", List.of(new Role(1L, "ENDERECO_MANAGE", "", List.of()))),
                LocalDate.of(2000, 5, 5), SexoEnum.M, "52998224725", "11999999999", new Carrinho());
        return new AutenticacaoService.Resultado("jwt", new Conta(new IdentidadeConta(TipoConta.CLIENTE, 7L), cliente),
                "refresh", expira);
    }

    @Test
    void entrarAutenticadoDevolveTokensESemPendencia() {
        when(service.entrar(any())).thenReturn(new LoginExternoService.Autenticado(sessaoDeCliente()));

        var resultado = controller.entrar(google);

        assertThat(resultado.autenticado()).isTrue();
        assertThat(resultado.auth().token()).isEqualTo("jwt");
        assertThat(resultado.auth().roles()).containsExactly("ROLE_ENDERECO_MANAGE");
        assertThat(resultado.etapa()).isNull();
        var captor = ArgumentCaptor.forClass(IdentidadeExterna.class);
        verify(service).entrar(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-1",
                "luffy@gmail.com", true, "Monkey D. Luffy"));
    }

    @Test
    void entrarPendenteDevolveEtapaETokenSemExporNoToString() {
        when(service.entrar(any())).thenReturn(
                new LoginExternoService.Pendente(EtapaLoginExterno.COMPLETAR_CADASTRO, "token-opaco", expira));

        var resultado = controller.entrar(google);

        assertThat(resultado.autenticado()).isFalse();
        assertThat(resultado.etapa()).isEqualTo(EtapaLoginExterno.COMPLETAR_CADASTRO);
        assertThat(resultado.tokenPendente()).isEqualTo("token-opaco");
        assertThat(resultado.pendenteExpiraEm()).isEqualTo(expira);
        assertThat(resultado.toString()).doesNotContain("token-opaco");
        assertThat(google.toString()).doesNotContain("sub-1", "luffy@gmail.com");
    }

    @Test
    void consultarCadastroDevolveEmailENomeDoProvedor() {
        when(service.consultarPendente("tok", EtapaLoginExterno.COMPLETAR_CADASTRO)).thenReturn(
                new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-1", "luffy@gmail.com", true, "Monkey D. Luffy"));

        var pendente = controller.consultarCadastro("tok");

        assertThat(pendente.email()).isEqualTo("luffy@gmail.com");
        assertThat(pendente.nome()).isEqualTo("Monkey D. Luffy");
    }

    @Test
    void consultarVinculoUsaAEtapaDeVinculo() {
        when(service.consultarPendente("tok", EtapaLoginExterno.CONFIRMAR_VINCULO)).thenReturn(
                new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-1", "luffy@gmail.com", true, null));

        assertThat(controller.consultarVinculo("tok").email()).isEqualTo("luffy@gmail.com");
    }

    @Test
    void concluirCadastroRepassaOsDadosDoFormulario() {
        when(service.concluirCadastro(eq("tok"), any())).thenReturn(sessaoDeCliente());
        var dados = new CadastroLoginExternoInDto("luffy_google", "Monkey D. Luffy", LocalDate.of(2000, 5, 5),
                SexoEnum.M, "52998224725", "11999999999");

        var auth = controller.concluirCadastro("tok", dados);

        assertThat(auth.token()).isEqualTo("jwt");
        var captor = ArgumentCaptor.forClass(Cliente.class);
        verify(service).concluirCadastro(eq("tok"), captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo("luffy_google");
        assertThat(captor.getValue().getCpf()).isEqualTo("52998224725");
        assertThat(captor.getValue().getDataNascimento()).isEqualTo(LocalDate.of(2000, 5, 5));
    }

    @Test
    void confirmarVinculoRepassaTokenESenha() {
        when(service.confirmarVinculo("tok", "senha")).thenReturn(sessaoDeCliente());

        assertThat(controller.confirmarVinculo("tok", "senha").token()).isEqualTo("jwt");
    }
}
