package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeExterna;
import br.com.fiap.rei_dos_piratas.domain.entity.LoginExternoPendente;
import br.com.fiap.rei_dos_piratas.domain.entity.VinculoLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ContaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.LoginExternoPendenteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PerfilRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class LoginExternoPersistenciaIntegrationTest {

    @Autowired ClienteRepository clientes;
    @Autowired ContaRepository contas;
    @Autowired PerfilRepository perfis;
    @Autowired LoginExternoPendenteRepository pendentes;
    @Autowired EntityManager em;

    private final Instant agora = Instant.parse("2026-12-03T12:00:00Z");

    private IdentidadeExterna google(String sujeito, String email) {
        return new IdentidadeExterna(ProvedorIdentidade.GOOGLE, sujeito, email, true, "Monkey D. Luffy");
    }

    private Cliente cliente(String senha, String email, String cpf, String userName) {
        Cliente cliente = new Cliente(userName, "Monkey D. Luffy", email, senha,
                LocalDate.of(2000, 5, 5), SexoEnum.M, cpf, "11999999999");
        cliente.setPerfil(perfis.findByNomeWithRoles("CLIENT"));
        return cliente;
    }

    @Test
    void deveGravarClienteSoComGoogleSemSenhaEAcharPeloVinculo() {
        Cliente novo = cliente(null, "luffy@login-externo.test", "52998224725", "luffy_google");
        novo.vincular(google("sub-luffy", "luffy@login-externo.test"));

        Cliente criado = clientes.create(novo);
        em.flush();
        em.clear();

        var conta = contas.findByLoginExterno(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-luffy"));
        assertThat(conta).isPresent();
        assertThat(conta.get().identidade().tipo()).isEqualTo(TipoConta.CLIENTE);
        assertThat(conta.get().identidade().id()).isEqualTo(criado.getId());
        assertThat(conta.get().usuario().getSenha()).isNull();
        assertThat(((Cliente) conta.get().usuario()).getVinculos())
                .containsExactly(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-luffy"));
    }

    @Test
    void deveGravarVinculoNaAtualizacaoDeClienteExistente() {
        Cliente criado = clientes.create(cliente("hash-da-senha", "zoro@login-externo.test", "11144477735", "zoro_local"));
        em.flush();

        criado.vincular(google("sub-zoro", "zoro@login-externo.test"));
        clientes.update(criado);
        em.flush();
        em.clear();

        assertThat(contas.findByLoginExterno(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-zoro")))
                .get().extracting(c -> c.identidade().id()).isEqualTo(criado.getId());
        assertThat(clientes.findById(criado.getId()).getSenha()).isEqualTo("hash-da-senha");
    }

    @Test
    void naoAchaContaPorVinculoInexistente() {
        assertThat(contas.findByLoginExterno(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-inexistente")))
                .isEmpty();
    }

    @Test
    void deveGravarEAcharPendentePeloHashDoToken() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO,
                google("sub-nami", "nami@login-externo.test"), "a".repeat(64), agora);

        pendentes.salvar(pendente);
        em.flush();
        em.clear();

        var lido = pendentes.findByTokenHashParaAtualizar("a".repeat(64)).orElseThrow();
        assertThat(lido.getId()).isEqualTo(pendente.getId());
        assertThat(lido.getEtapa()).isEqualTo(EtapaLoginExterno.COMPLETAR_CADASTRO);
        assertThat(lido.getIdentidade()).isEqualTo(pendente.getIdentidade());
        assertThat(lido.getExpiraEm()).isEqualTo(pendente.getExpiraEm());
    }

    @Test
    void novoPendenteDoMesmoSujeitoSubstituiOAnterior() {
        var identidade = google("sub-usopp", "usopp@login-externo.test");
        pendentes.salvar(LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade, "b".repeat(64), agora));
        em.flush();

        pendentes.salvar(LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade, "c".repeat(64), agora));
        em.flush();
        em.clear();

        assertThat(pendentes.findByTokenHashParaAtualizar("b".repeat(64))).isEmpty();
        assertThat(pendentes.findByTokenHashParaAtualizar("c".repeat(64))).isPresent();
    }

    @Test
    void deveRemoverPendente() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.CONFIRMAR_VINCULO,
                google("sub-sanji", "sanji@login-externo.test"), "d".repeat(64), agora);
        pendentes.salvar(pendente);
        em.flush();

        pendentes.remover(pendente.getId());
        em.flush();
        em.clear();

        assertThat(pendentes.findByTokenHashParaAtualizar("d".repeat(64))).isEmpty();
    }
}
