package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.FuncionarioRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PerfilRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaEmailEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaClienteEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaFuncionarioEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaUsuarioEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaEmailMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaEmailEntityRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class EmailPersistenciaIntegrationTest {

    private static final long PEDIDO_ID = 9600L;
    private static final long FUNCIONARIO_ID = 1L;
    private static final LocalDateTime ENVIO = LocalDateTime.of(2026, 12, 7, 10, 30);

    @Autowired EntityManager em;
    @Autowired JpaEmailEntityRepository emails;
    @Autowired ClienteRepository clientes;
    @Autowired PerfilRepository perfis;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired EmailRepository emailRepository;

    private Long clienteId;

    @BeforeEach
    void dados() {
        Cliente cliente = new Cliente("cliente_email", "Cliente Email Teste", "cliente@email.test", "senha-forte",
                LocalDate.of(1990, 1, 1), SexoEnum.M, "52998224725", "11987654321");
        cliente.setPerfil(perfis.findByNomeWithRoles("CLIENT"));
        clienteId = clientes.create(cliente).getId();
        em.createNativeQuery("""
                INSERT INTO PEDIDOS (id, data_pedido, valor_total, valor_frete, status, cliente_id, endereco_entrega_id, pedido_frete)
                VALUES (9600, CURRENT_DATE, 29.90, 10, 'PREPARANDO_ENVIO', %d, (SELECT MIN(id) FROM ENDERECO), NULL)
                """.formatted(clienteId)).executeUpdate();
    }

    private Long gravar(Email email, JpaUsuarioEntity destinatarioJpa) {
        JpaEmailEntity salvo = emails.save(JpaEmailMapper.toJpaEntity(email, destinatarioJpa));
        em.flush();
        em.clear();
        return salvo.getId();
    }

    private Email ler(Long id) {
        return JpaEmailMapper.toEntity(emails.findById(id).orElseThrow());
    }

    @Test
    void deveGravarELerEmailDeClienteComPedido() {
        JpaClienteEntity clienteJpa = em.find(JpaClienteEntity.class, clienteId);
        Email email = new Email(null, null, "cliente@email.test", TipoEmailEnum.CONFIRMACAO_PEDIDO,
                "Pedido 9600 confirmado", "Seu pedido foi confirmado.", true, PEDIDO_ID, ENVIO);

        Email lido = ler(gravar(email, clienteJpa));

        assertThat(lido.getId()).isNotNull();
        assertThat(lido.getDestinatario()).isInstanceOf(Cliente.class);
        assertThat(lido.getDestinatario().getId()).isEqualTo(clienteId);
        assertThat(lido.getEnderecoDestino()).isEqualTo("cliente@email.test");
        assertThat(lido.getTipo()).isEqualTo(TipoEmailEnum.CONFIRMACAO_PEDIDO);
        assertThat(lido.getAssunto()).isEqualTo("Pedido 9600 confirmado");
        assertThat(lido.getTexto()).isEqualTo("Seu pedido foi confirmado.");
        assertThat(lido.isAnexo()).isTrue();
        assertThat(lido.getPedidoId()).isEqualTo(PEDIDO_ID);
        assertThat(lido.getDataEnvio()).isEqualTo(ENVIO);
    }

    @Test
    void deveGravarELerEmailDeFuncionarioSemPedidoAindaNaoEnviado() {
        JpaFuncionarioEntity funcionarioJpa = em.find(JpaFuncionarioEntity.class, FUNCIONARIO_ID);
        Email email = new Email(null, null, "funcionario@email.test", TipoEmailEnum.CONFIRMACAO_EMAIL,
                "Confirme seu e-mail", "x".repeat(5000), false, null, null);

        Email lido = ler(gravar(email, funcionarioJpa));

        assertThat(lido.getDestinatario()).isInstanceOf(Funcionario.class);
        assertThat(lido.getDestinatario().getId()).isEqualTo(FUNCIONARIO_ID);
        assertThat(lido.getTexto()).hasSize(5000);
        assertThat(lido.getPedidoId()).isNull();
        assertThat(lido.foiEnviado()).isFalse();
    }

    private void inserirNativo(String cliente, String funcionario) {
        em.createNativeQuery("""
                INSERT INTO EMAILS (cliente_id, funcionario_id, endereco_destino, tipo, assunto, texto, anexo)
                VALUES (%s, %s, 'x@email.test', 'NOTA_FISCAL', 'Assunto', 'Texto', false)
                """.formatted(cliente, funcionario)).executeUpdate();
    }

    @Test
    void bancoAceitaEmailComExatamenteUmDestinatario() {
        inserirNativo(String.valueOf(clienteId), "NULL");
        inserirNativo("NULL", String.valueOf(FUNCIONARIO_ID));

        assertThat(emails.count()).isEqualTo(2);
    }

    @Test
    void bancoRecusaEmailSemDestinatario() {
        assertThatThrownBy(() -> inserirNativo("NULL", "NULL")).isInstanceOf(PersistenceException.class);
    }

    @Test
    void bancoRecusaEmailComClienteEFuncionarioAoMesmoTempo() {
        assertThatThrownBy(() -> inserirNativo(String.valueOf(clienteId), String.valueOf(FUNCIONARIO_ID)))
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    void bancoRecusaTipoDeEmailDesconhecido() {
        assertThatThrownBy(() -> em.createNativeQuery("""
                INSERT INTO EMAILS (cliente_id, endereco_destino, tipo, assunto, texto, anexo)
                VALUES (%d, 'x@email.test', 'PROPAGANDA', 'Assunto', 'Texto', false)
                """.formatted(clienteId)).executeUpdate()).isInstanceOf(PersistenceException.class);
    }

    @ParameterizedTest
    @EnumSource(TipoEmailEnum.class)
    void bancoAceitaTodosOsTiposDeEmail(TipoEmailEnum tipo) {
        em.createNativeQuery("""
                INSERT INTO EMAILS (cliente_id, endereco_destino, tipo, assunto, texto, anexo)
                VALUES (%d, 'x@email.test', '%s', 'Assunto', 'Texto', false)
                """.formatted(clienteId, tipo.name())).executeUpdate();

        assertThat(emails.count()).isEqualTo(1);
    }

    @Test
    void repositorioGravaEmailDeClienteELeComODestinatario() {
        Email novo = Email.novo(clientes.findById(clienteId), TipoEmailEnum.CONFIRMACAO_PEDIDO,
                "Pedido confirmado", "<p>Confirmado</p>", false, PEDIDO_ID);

        Long id = emailRepository.salvar(novo).getId();
        em.flush();
        em.clear();

        Email lido = emailRepository.findById(id);
        assertThat(lido.getDestinatario()).isInstanceOf(Cliente.class);
        assertThat(lido.getDestinatario().getId()).isEqualTo(clienteId);
        assertThat(lido.getEnderecoDestino()).isEqualTo("cliente@email.test");
        assertThat(lido.getPedidoId()).isEqualTo(PEDIDO_ID);
        assertThat(lido.foiEnviado()).isFalse();
    }

    @Test
    void repositorioGravaEmailDeFuncionario() {
        Email novo = Email.novo(funcionarios.findById(FUNCIONARIO_ID), TipoEmailEnum.RECUPERACAO_SENHA,
                "Recuperar senha", "<p>Link</p>", false, null);

        Long id = emailRepository.salvar(novo).getId();
        em.flush();
        em.clear();

        Email lido = emailRepository.findById(id);
        assertThat(lido.getDestinatario()).isInstanceOf(Funcionario.class);
        assertThat(lido.getDestinatario().getId()).isEqualTo(FUNCIONARIO_ID);
    }

    @Test
    void repositorioAtualizaADataDeEnvio() {
        Email salvo = emailRepository.salvar(Email.novo(clientes.findById(clienteId), TipoEmailEnum.NOTA_FISCAL,
                "Sua nota fiscal", "<p>Nota</p>", true, PEDIDO_ID));
        em.flush();
        em.clear();

        Email relido = emailRepository.findById(salvo.getId());
        relido.registrarEnvio(ENVIO);
        emailRepository.salvar(relido);
        em.flush();
        em.clear();

        assertThat(emailRepository.findById(salvo.getId()).getDataEnvio()).isEqualTo(ENVIO);
        assertThat(emails.count()).isEqualTo(1);
    }

    @Test
    void repositorioLancaNoSuchElementParaIdInexistente() {
        assertThatThrownBy(() -> emailRepository.findById(-1L)).isInstanceOf(java.util.NoSuchElementException.class);
    }

    @Test
    void repositorioRecusaDestinatarioSemCadastro() {
        Cliente semCadastro = new Cliente("sem_cadastro", "Cliente Sem Cadastro", "sem@email.test", "senha-forte",
                LocalDate.of(1990, 1, 1), SexoEnum.F, "11144477735", "11987654321");
        Email email = Email.novo(semCadastro, TipoEmailEnum.CONFIRMACAO_EMAIL, "Confirme", "<p>Link</p>", false, null);

        assertThatThrownBy(() -> emailRepository.salvar(email))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException.class);
        assertThat(emails.count()).isZero();
    }
}
