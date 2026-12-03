package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.application.service.LoginExternoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeExterna;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Login com Google de ponta a ponta no banco (H2 + Flyway), sem chamar o Google. */
@SpringBootTest
@Transactional
class LoginExternoFluxoIntegrationTest {

    @Autowired LoginExternoService loginExterno;
    @Autowired EntityManager em;
    @Autowired PasswordEncoder encoder;

    private IdentidadeExterna google(String sujeito, String email) {
        return new IdentidadeExterna(ProvedorIdentidade.GOOGLE, sujeito, email, true, "Monkey D. Luffy");
    }

    private Cliente dados(String userName, String cpf) {
        return new Cliente(userName, "Monkey D. Luffy", null, null, LocalDate.of(2000, 5, 5), SexoEnum.M, cpf,
                "11999999999");
    }

    @Test
    void emailNovoCompletaOCadastroEDepoisEntraDiretoPeloVinculo() {
        var pendente = (LoginExternoService.Pendente) loginExterno.entrar(google("sub-fluxo-1", "fluxo1@login-externo.test"));
        assertThat(pendente.etapa()).isEqualTo(EtapaLoginExterno.COMPLETAR_CADASTRO);

        var cadastro = loginExterno.concluirCadastro(pendente.token(), dados("fluxo_google_1", "52998224725"));
        em.flush();
        em.clear();

        assertThat(cadastro.conta().identidade().tipo()).isEqualTo(TipoConta.CLIENTE);
        assertThat(cadastro.token()).isNotBlank();
        Object senha = em.createNativeQuery("SELECT senha FROM CLIENTES WHERE email = 'fluxo1@login-externo.test'")
                .getSingleResult();
        assertThat(senha).isNull();

        var segundoLogin = loginExterno.entrar(google("sub-fluxo-1", "fluxo1@login-externo.test"));
        assertThat(segundoLogin).isInstanceOf(LoginExternoService.Autenticado.class);
        assertThat(((LoginExternoService.Autenticado) segundoLogin).sessao().conta().identidade())
                .isEqualTo(cadastro.conta().identidade());
        assertThatThrownBy(() -> loginExterno.concluirCadastro(pendente.token(), dados("outro", "11144477735")))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
    }

    @Test
    void contaLocalSoRecebeOVinculoDepoisDaSenha() {
        em.createNativeQuery("INSERT INTO CARRINHOS (id) VALUES (98001)").executeUpdate();
        em.createNativeQuery("INSERT INTO CLIENTES (id, user_name, nome_completo, email, senha, usuario_ativo, "
                        + "data_cadastro, perfil_id, data_nascimento, sexo, cpf, celular, carrinho_id) VALUES "
                        + "(98001, 'local_fluxo', 'Cliente Local', 'local@login-externo.test', :senha, true, CURRENT_DATE, "
                        + "(SELECT id FROM PERFIS WHERE nome = 'CLIENT'), DATE '1990-01-01', 'M', '11144477735', "
                        + "'11999999999', 98001)")
                .setParameter("senha", encoder.encode("SenhaSegura123")).executeUpdate();
        em.clear();

        var pendente = (LoginExternoService.Pendente) loginExterno.entrar(google("sub-fluxo-2", "local@login-externo.test"));
        assertThat(pendente.etapa()).isEqualTo(EtapaLoginExterno.CONFIRMAR_VINCULO);
        assertThatThrownBy(() -> loginExterno.confirmarVinculo(pendente.token(), "senha-errada"))
                .isInstanceOf(CredenciaisInvalidasException.class);

        var sessao = loginExterno.confirmarVinculo(pendente.token(), "SenhaSegura123");
        em.flush();
        em.clear();

        assertThat(sessao.conta().identidade().id()).isEqualTo(98001L);
        var depois = loginExterno.entrar(google("sub-fluxo-2", "local@login-externo.test"));
        assertThat(depois).isInstanceOf(LoginExternoService.Autenticado.class);
    }
}
