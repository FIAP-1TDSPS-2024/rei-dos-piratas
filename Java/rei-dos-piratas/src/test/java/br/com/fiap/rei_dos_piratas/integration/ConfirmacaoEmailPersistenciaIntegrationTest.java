package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenEmitido;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PerfilRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.TokenUsuarioRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ConfirmacaoEmailPersistenciaIntegrationTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T13:00:00Z");

    @Autowired EntityManager em;
    @Autowired ClienteRepository clientes;
    @Autowired PerfilRepository perfis;
    @Autowired TokenUsuarioRepository tokens;

    private Long clienteId;

    @BeforeEach
    void dados() {
        Cliente cliente = new Cliente("cliente_confirmacao", "Cliente Confirmacao", "confirmacao@email.test",
                "senha-forte", LocalDate.of(1990, 1, 1), SexoEnum.F, "52998224725", "11987654321");
        cliente.setPerfil(perfis.findByNomeWithRoles("CLIENT"));
        clienteId = clientes.create(cliente).getId();
        limparContexto();
    }

    private void limparContexto() {
        em.flush();
        em.clear();
    }

    @Test
    void clienteCriadoComSenhaFicaPendente() {
        assertThat(clientes.findById(clienteId).emailConfirmado()).isFalse();
    }

    @Test
    void clienteCriadoJaConfirmadoGuardaOInstante() {
        Cliente cliente = new Cliente("cliente_google", "Cliente Google", "google@email.test", null,
                LocalDate.of(1990, 1, 1), SexoEnum.M, "11144477735", "11987654321");
        cliente.setPerfil(perfis.findByNomeWithRoles("CLIENT"));
        cliente.confirmarEmail(AGORA);

        Long id = clientes.create(cliente).getId();
        limparContexto();

        assertThat(clientes.findById(id).getEmailConfirmadoEm()).isEqualTo(AGORA);
    }

    @Test
    void updateGravaAConfirmacao() {
        Cliente cliente = clientes.findById(clienteId);
        cliente.confirmarEmail(AGORA);

        clientes.update(cliente);
        limparContexto();

        assertThat(clientes.findById(clienteId).getEmailConfirmadoEm()).isEqualTo(AGORA);
    }

    @Test
    void updateSemAConfirmacaoNaoApagaAConfirmacaoGravada() {
        Cliente cliente = clientes.findById(clienteId);
        cliente.confirmarEmail(AGORA);
        clientes.update(cliente);
        limparContexto();

        Cliente semConfirmacao = clientes.findById(clienteId);
        semConfirmacao.setEmailConfirmadoEm(null);
        clientes.update(semConfirmacao);
        limparContexto();

        assertThat(clientes.findById(clienteId).getEmailConfirmadoEm()).isEqualTo(AGORA);
    }

    @Test
    void gravaELeTokenPeloHash() {
        TokenEmitido emitido = TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA);

        tokens.salvar(emitido.token());
        limparContexto();

        TokenUsuario lido = tokens.findByHashParaAtualizar(TokenUsuario.hash(emitido.segredo())).orElseThrow();
        assertThat(lido.getId()).isNotNull();
        assertThat(lido.getClienteId()).isEqualTo(clienteId);
        assertThat(lido.getFinalidade()).isEqualTo(FinalidadeToken.CONFIRMACAO_EMAIL);
        assertThat(lido.getCriadoEm()).isEqualTo(AGORA);
        assertThat(lido.getExpiraEm()).isEqualTo(emitido.token().getExpiraEm());
        assertThat(lido.getUsadoEm()).isNull();
    }

    @Test
    void gravaTokenDeRedefinicaoDeSenha() {
        TokenEmitido emitido = TokenUsuario.emitir(clienteId, FinalidadeToken.REDEFINICAO_SENHA, AGORA);

        tokens.salvar(emitido.token());
        limparContexto();

        TokenUsuario lido = tokens.findByHashParaAtualizar(TokenUsuario.hash(emitido.segredo())).orElseThrow();
        assertThat(lido.getFinalidade()).isEqualTo(FinalidadeToken.REDEFINICAO_SENHA);
        assertThat(lido.getExpiraEm()).isEqualTo(AGORA.plus(java.time.Duration.ofMinutes(60)));
    }

    @Test
    void hashDesconhecidoNaoEncontraToken() {
        assertThat(tokens.findByHashParaAtualizar(TokenUsuario.hash("desconhecido"))).isEmpty();
    }

    @Test
    void salvarTokenUsadoAtualizaOMesmoRegistro() {
        TokenEmitido emitido = TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA);
        TokenUsuario salvo = tokens.salvar(emitido.token());
        limparContexto();

        TokenUsuario lido = tokens.findByHashParaAtualizar(salvo.getTokenHash()).orElseThrow();
        lido.usar(AGORA.plusSeconds(60));
        tokens.salvar(lido);
        limparContexto();

        assertThat(tokens.findByHashParaAtualizar(salvo.getTokenHash()).orElseThrow().getUsadoEm())
                .isEqualTo(AGORA.plusSeconds(60));
        assertThat(contarTokens()).isEqualTo(1);
    }

    @Test
    void listaSoOsTokensNaoUsadosDoClienteEFinalidade() {
        TokenUsuario usado = TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA).token();
        usado.usar(AGORA.plusSeconds(1));
        tokens.salvar(usado);
        TokenUsuario aberto = tokens.salvar(
                TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA.plusSeconds(5)).token());
        limparContexto();

        assertThat(tokens.findNaoUsados(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL))
                .singleElement()
                .satisfies(t -> assertThat(t.getId()).isEqualTo(aberto.getId()));
    }

    @Test
    void maisRecenteEOUltimoEmitido() {
        tokens.salvar(TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA).token());
        tokens.salvar(TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA.plusSeconds(90)).token());
        limparContexto();

        assertThat(tokens.findMaisRecente(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL))
                .get().extracting(TokenUsuario::getCriadoEm).isEqualTo(AGORA.plusSeconds(90));
    }

    @Test
    void clienteSemTokenNaoTemMaisRecente() {
        assertThat(tokens.findMaisRecente(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL)).isEmpty();
    }

    @Test
    void bancoRecusaHashRepetido() {
        TokenUsuario token = TokenUsuario.emitir(clienteId, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA).token();
        inserirNativo(token.getTokenHash(), "CONFIRMACAO_EMAIL");

        assertThatThrownBy(() -> inserirNativo(token.getTokenHash(), "CONFIRMACAO_EMAIL"))
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    void bancoRecusaFinalidadeDesconhecida() {
        assertThatThrownBy(() -> inserirNativo("a".repeat(64), "OUTRA"))
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    void backfillConfirmaClientesExistentesESoUmaVez() throws Exception {
        String script = new ClassPathResource("db.migracao/V57__confirma_email_clientes_existentes.SQL")
                .getContentAsString(StandardCharsets.UTF_8);

        em.createNativeQuery(script).executeUpdate();
        limparContexto();
        Instant confirmadoEm = clientes.findById(clienteId).getEmailConfirmadoEm();
        em.createNativeQuery(script).executeUpdate();
        limparContexto();

        assertThat(confirmadoEm).isNotNull();
        assertThat(clientes.findById(clienteId).getEmailConfirmadoEm()).isEqualTo(confirmadoEm);
    }

    private void inserirNativo(String hash, String finalidade) {
        em.createNativeQuery("""
                INSERT INTO TOKENS_USUARIO (cliente_id, finalidade, token_hash, criado_em, expira_em)
                VALUES (%d, '%s', '%s', TIMESTAMP '2026-12-08 13:00:00', TIMESTAMP '2026-12-09 13:00:00')
                """.formatted(clienteId, finalidade, hash)).executeUpdate();
    }

    private long contarTokens() {
        return ((Number) em.createNativeQuery("SELECT COUNT(*) FROM TOKENS_USUARIO").getSingleResult()).longValue();
    }
}
