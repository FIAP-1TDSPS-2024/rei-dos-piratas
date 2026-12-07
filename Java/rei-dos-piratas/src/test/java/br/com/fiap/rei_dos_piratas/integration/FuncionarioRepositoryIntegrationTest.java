package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.domain.repository.FuncionarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Leituras chamadas fora de transação (ex.: por um serviço que delimita as próprias transações).
 * Sem @Transactional de propósito: o mapper acessa o perfil, que é LAZY.
 */
@SpringBootTest
class FuncionarioRepositoryIntegrationTest {

    private static final long FUNCIONARIO_ID = 1L;

    @Autowired FuncionarioRepository funcionarios;

    @Test
    void findByIdForaDeTransacaoTrazOPerfil() {
        Funcionario funcionario = funcionarios.findById(FUNCIONARIO_ID);

        assertThat(funcionario.getPerfil()).isNotNull();
        assertThat(funcionario.getPerfil().getNome()).isNotBlank();
    }

    @Test
    void findByUsernameForaDeTransacaoTrazOPerfil() {
        String username = funcionarios.findByIdWithRoles(FUNCIONARIO_ID).getUsername();

        Funcionario funcionario = funcionarios.findByUsername(username);

        assertThat(funcionario.getPerfil().getNome()).isNotBlank();
    }

    @Test
    void listagensForaDeTransacaoTrazemOPerfil() {
        assertThat(funcionarios.listAll(0, 10).pageItems())
                .isNotEmpty()
                .allSatisfy(f -> assertThat(f.getPerfil().getNome()).isNotBlank());
        assertThat(funcionarios.findAllByUsuarioAtivoTrue(0, 10).pageItems())
                .isNotEmpty()
                .allSatisfy(f -> assertThat(f.getPerfil().getNome()).isNotBlank());
    }
}
