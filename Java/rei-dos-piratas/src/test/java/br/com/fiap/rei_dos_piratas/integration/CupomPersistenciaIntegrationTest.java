package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.GrupoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.RegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.UsoCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoRegraCupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PerfilRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.UsoCupomRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom.*;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class CupomPersistenciaIntegrationTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T15:00:00Z");
    private static final long FUNCIONARIO_ID = 1L;
    private static final long PEDIDO_1 = 9700L;
    private static final long PEDIDO_2 = 9701L;
    private static final long PEDIDO_3 = 9702L;

    @Autowired EntityManager em;
    @Autowired CupomRepository cupons;
    @Autowired UsoCupomRepository usos;
    @Autowired CatalogoRegraCupomRepository catalogoRegras;
    @Autowired ClienteRepository clientes;
    @Autowired PerfilRepository perfis;

    private Long clienteId;
    private Long outroClienteId;

    @BeforeEach
    void dados() {
        clienteId = cliente("cliente_cupom", "cupom@email.test", "52998224725");
        outroClienteId = cliente("outro_cupom", "outro.cupom@email.test", "11144477735");
        pedido(PEDIDO_1, clienteId);
        pedido(PEDIDO_2, clienteId);
        pedido(PEDIDO_3, outroClienteId);
        limparContexto();
    }

    private Long cliente(String username, String email, String cpf) {
        Cliente cliente = new Cliente(username, "Cliente Cupom", email, "senha-forte",
                LocalDate.of(1990, 1, 1), SexoEnum.M, cpf, "11987654321");
        cliente.setPerfil(perfis.findByNomeWithRoles("CLIENT"));
        return clientes.create(cliente).getId();
    }

    private void pedido(long id, Long cliente) {
        em.createNativeQuery("""
                INSERT INTO PEDIDOS (id, data_pedido, valor_total, valor_frete, status, cliente_id, endereco_entrega_id, pedido_frete)
                VALUES (%d, CURRENT_DATE, 29.90, 10, 'AGUARDANDO_PAGAMENTO', %d, (SELECT MIN(id) FROM ENDERECO), NULL)
                """.formatted(id, cliente)).executeUpdate();
    }

    private void limparContexto() {
        em.flush();
        em.clear();
    }

    private static Cupom.CupomBuilder cupom(String codigo) {
        return Cupom.builder()
                .codigo(codigo)
                .descricao("Cupom de teste")
                .alvo(AlvoDescontoEnum.ITENS)
                .tipoDesconto(TipoDescontoEnum.PERCENTUAL)
                .valor(new BigDecimal("10.00"))
                .valorMaximoDesconto(new BigDecimal("50.00"))
                .validoDe(AGORA.minus(Duration.ofDays(1)))
                .validoAte(AGORA.plus(Duration.ofDays(30)))
                .limiteUsos(100)
                .limiteUsosPorCliente(1)
                .ativo(true)
                .funcionarioId(FUNCIONARIO_ID)
                .criadoEm(AGORA)
                .grupos(List.of());
    }

    private Long gravar(Cupom cupom) {
        Long id = cupons.salvar(cupom).getId();
        limparContexto();
        return id;
    }

    @Test
    void catalogoDeCamposEspelhaOsCamposDoDominio() {
        @SuppressWarnings("unchecked")
        List<Object[]> linhas = em.createNativeQuery("SELECT codigo, entidade, tipo_dado FROM CAMPOS_REGRA_CUPOM")
                .getResultList();

        Set<String> doBanco = linhas.stream().map(l -> l[0] + "/" + l[1] + "/" + l[2]).collect(Collectors.toSet());
        Set<String> doDominio = Arrays.stream(CampoRegraCupom.values())
                .map(c -> c.name() + "/" + c.entidade() + "/" + c.tipoDado()).collect(Collectors.toSet());
        assertThat(doBanco).isEqualTo(doDominio);
    }

    @Test
    void catalogoDeOperadoresEspelhaOsOperadoresDoDominio() {
        @SuppressWarnings("unchecked")
        List<String> doBanco = em.createNativeQuery("SELECT codigo FROM OPERADORES_REGRA_CUPOM").getResultList();

        assertThat(Set.copyOf(doBanco)).isEqualTo(Arrays.stream(OperadorRegraCupom.values())
                .map(Enum::name).collect(Collectors.toSet()));
    }

    @Test
    void deveGravarELerCupomComGruposECondicoes() {
        Cupom cupom = cupom("ANIVERSARIO").grupos(List.of(
                new GrupoRegraCupom(null, 1, List.of(
                        RegraCupom.comValor(PRODUTO_CATEGORIA, EM_LISTA, "ACAO;AVENTURA"),
                        RegraCupom.comValor(PEDIDO_SUBTOTAL, MAIOR_OU_IGUAL, "100"))),
                new GrupoRegraCupom(null, 2, List.of(
                        RegraCupom.comValor(CLIENTE_ANIVERSARIANTE_DO_MES, IGUAL, "true"))))).build();

        Cupom lido = cupons.findById(gravar(cupom));

        assertThat(lido.getId()).isNotNull();
        assertThat(lido.getCodigo()).isEqualTo("ANIVERSARIO");
        assertThat(lido.getDescricao()).isEqualTo("Cupom de teste");
        assertThat(lido.getAlvo()).isEqualTo(AlvoDescontoEnum.ITENS);
        assertThat(lido.getTipoDesconto()).isEqualTo(TipoDescontoEnum.PERCENTUAL);
        assertThat(lido.getValor()).isEqualByComparingTo("10.00");
        assertThat(lido.getValorMaximoDesconto()).isEqualByComparingTo("50.00");
        assertThat(lido.getValidoDe()).isEqualTo(AGORA.minus(Duration.ofDays(1)));
        assertThat(lido.getValidoAte()).isEqualTo(AGORA.plus(Duration.ofDays(30)));
        assertThat(lido.getLimiteUsos()).isEqualTo(100);
        assertThat(lido.getUsos()).isZero();
        assertThat(lido.getLimiteUsosPorCliente()).isEqualTo(1);
        assertThat(lido.isAtivo()).isTrue();
        assertThat(lido.getFuncionarioId()).isEqualTo(FUNCIONARIO_ID);
        assertThat(lido.getCriadoEm()).isEqualTo(AGORA);

        assertThat(lido.getGrupos()).extracting(GrupoRegraCupom::getOrdem).containsExactly(1, 2);
        assertThat(lido.getGrupos().get(0).getRegras())
                .extracting(RegraCupom::getCampo, RegraCupom::getOperador, RegraCupom::getValor)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(PRODUTO_CATEGORIA, EM_LISTA, "ACAO;AVENTURA"),
                        org.assertj.core.groups.Tuple.tuple(PEDIDO_SUBTOTAL, MAIOR_OU_IGUAL, "100"));
        RegraCupom aniversario = lido.getGrupos().get(1).getRegras().get(0);
        assertThat(aniversario.getCampo()).isEqualTo(CLIENTE_ANIVERSARIANTE_DO_MES);
        assertThat(aniversario.getValor()).isEqualTo("true");
        assertThat(aniversario.getId()).isNotNull();
    }

    @Test
    void cupomSemLimitesNemGruposEGravado() {
        Cupom lido = cupons.findById(gravar(cupom("SEMLIMITE").valorMaximoDesconto(null).limiteUsos(null)
                .limiteUsosPorCliente(null).descricao(null).build()));

        assertThat(lido.getLimiteUsos()).isNull();
        assertThat(lido.getLimiteUsosPorCliente()).isNull();
        assertThat(lido.getValorMaximoDesconto()).isNull();
        assertThat(lido.getDescricao()).isNull();
        assertThat(lido.getGrupos()).isEmpty();
    }

    @Test
    void encontraPeloCodigo() {
        Long id = gravar(cupom("FRETEGRATIS").build());

        assertThat(cupons.findByCodigo("FRETEGRATIS")).get().extracting(Cupom::getId).isEqualTo(id);
        assertThat(cupons.findByCodigo("NAOEXISTE")).isEmpty();
    }

    @Test
    void listagemVemDoMaisRecenteEPaginada() {
        gravar(cupom("ANTIGO").criadoEm(AGORA.minus(Duration.ofDays(3))).build());
        gravar(cupom("MEIO").criadoEm(AGORA.minus(Duration.ofDays(2))).build());
        gravar(cupom("RECENTE").criadoEm(AGORA.minus(Duration.ofDays(1))).build());

        Page<Cupom> primeira = cupons.listar(0, 2);
        Page<Cupom> segunda = cupons.listar(1, 2);

        assertThat(primeira.numberOfPages()).isEqualTo(2);
        assertThat(primeira.pageNumber()).isZero();
        assertThat(primeira.pageItems()).extracting(Cupom::getCodigo).containsExactly("RECENTE", "MEIO");
        assertThat(segunda.pageItems()).extracting(Cupom::getCodigo).containsExactly("ANTIGO");
    }

    @Test
    void listagemSemCuponsTemZeroPaginas() {
        Page<Cupom> pagina = cupons.listar(0, 20);

        assertThat(pagina.pageItems()).isEmpty();
        assertThat(pagina.numberOfPages()).isZero();
    }

    @Test
    void catalogoTrazTodosOsCamposEOperadoresComOsRotulos() {
        CatalogoRegrasCupom catalogo = catalogoRegras.carregar();

        assertThat(catalogo.campos()).hasSize(CampoRegraCupom.values().length);
        assertThat(catalogo.campos().get(0)).isEqualTo(new CatalogoRegrasCupom.Campo(PRODUTO_ID, "Produto específico"));
        assertThat(catalogo.operadores()).hasSize(OperadorRegraCupom.values().length)
                .contains(new CatalogoRegrasCupom.Operador(IGUAL, "é igual a"));
    }

    @Test
    void idInexistenteLancaNoSuchElement() {
        assertThatThrownBy(() -> cupons.findById(999_999L)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void codigoRepetidoERecusado() {
        gravar(cupom("REPETIDO").build());

        assertThatThrownBy(() -> cupons.salvar(cupom("REPETIDO").build()))
                .isInstanceOf(UniqueKeyDuplicatedException.class)
                .hasMessage("Já existe um cupom com esse código.");
    }

    @Test
    void edicaoSubstituiOsGruposEMantemOContadorDeUsos() {
        Long id = gravar(cupom("EDITAVEL").grupos(List.of(
                new GrupoRegraCupom(null, 1, List.of(RegraCupom.comValor(PEDIDO_UF_ENTREGA, IGUAL, "SP"))),
                new GrupoRegraCupom(null, 2, List.of(RegraCupom.comValor(PEDIDO_UF_ENTREGA, IGUAL, "RJ")))))
                .build());
        cupons.reservarUso(id);
        limparContexto();

        Cupom editado = cupons.findById(id).toBuilder().descricao("Editado").ativo(false).usos(0)
                .grupos(List.of(new GrupoRegraCupom(null, 1,
                        List.of(RegraCupom.comValor(PRODUTO_CONDICAO, IGUAL, "USADO"))))).build();
        gravar(editado);

        Cupom lido = cupons.findById(id);
        assertThat(lido.getDescricao()).isEqualTo("Editado");
        assertThat(lido.isAtivo()).isFalse();
        assertThat(lido.getUsos()).isEqualTo(1);
        assertThat(lido.getGrupos()).hasSize(1);
        assertThat(lido.getGrupos().get(0).getRegras()).singleElement()
                .extracting(RegraCupom::getCampo).isEqualTo(PRODUTO_CONDICAO);
        assertThat(((Number) em.createNativeQuery("SELECT COUNT(*) FROM REGRAS_CUPOM r JOIN GRUPOS_REGRA_CUPOM g "
                + "ON g.id = r.grupo_id WHERE g.cupom_id = " + id).getSingleResult()).longValue()).isEqualTo(1);
    }

    @Test
    void reservaDeUsoParaNoLimite() {
        Long id = gravar(cupom("LIMITADO").limiteUsos(2).build());

        assertThat(cupons.reservarUso(id)).isTrue();
        assertThat(cupons.reservarUso(id)).isTrue();
        assertThat(cupons.reservarUso(id)).isFalse();
        limparContexto();

        Cupom lido = cupons.findById(id);
        assertThat(lido.getUsos()).isEqualTo(2);
        assertThat(lido.esgotado()).isTrue();
    }

    @Test
    void cupomSemLimiteSempreReserva() {
        Long id = gravar(cupom("ILIMITADO").limiteUsos(null).build());

        for (int i = 0; i < 5; i++) {
            assertThat(cupons.reservarUso(id)).isTrue();
        }
        limparContexto();

        assertThat(cupons.findById(id).getUsos()).isEqualTo(5);
    }

    @Test
    void liberarDevolveOUsoSemFicarNegativo() {
        Long id = gravar(cupom("LIBERAVEL").limiteUsos(1).build());
        cupons.reservarUso(id);

        cupons.liberarUso(id);
        cupons.liberarUso(id);
        limparContexto();

        assertThat(cupons.findById(id).getUsos()).isZero();
        assertThat(cupons.reservarUso(id)).isTrue();
    }

    @Test
    void bancoRecusaCondicaoSemValor() {
        Long id = gravar(cupom("INVALIDO").grupos(List.of(new GrupoRegraCupom(null, 1,
                List.of(RegraCupom.comValor(PEDIDO_UF_ENTREGA, IGUAL, "SP"))))).build());

        assertThatThrownBy(() -> {
            em.createNativeQuery("UPDATE REGRAS_CUPOM SET valor = NULL WHERE grupo_id IN "
                    + "(SELECT id FROM GRUPOS_REGRA_CUPOM WHERE cupom_id = " + id + ")").executeUpdate();
            em.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void bancoRecusaPercentualAcimaDe100() {
        Long id = gravar(cupom("PERCENTUAL").build());

        assertThatThrownBy(() -> {
            em.createNativeQuery("UPDATE CUPONS SET valor = 100.01 WHERE id = " + id).executeUpdate();
            em.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void deveGravarELerUsoDoPedido() {
        Long cupomId = gravar(cupom("USADO").build());

        UsoCupom gravado = usos.salvar(UsoCupom.registrar(cupomId, PEDIDO_1, clienteId, new BigDecimal("7.50"), AGORA));
        limparContexto();

        UsoCupom lido = usos.findByPedidoId(PEDIDO_1).orElseThrow();
        assertThat(lido.getId()).isEqualTo(gravado.getId());
        assertThat(lido.getCupomId()).isEqualTo(cupomId);
        assertThat(lido.getClienteId()).isEqualTo(clienteId);
        assertThat(lido.getValorDesconto()).isEqualByComparingTo("7.50");
        assertThat(lido.getUsadoEm()).isEqualTo(AGORA);
        assertThat(lido.ativo()).isTrue();
        assertThat(usos.findByPedidoId(PEDIDO_2)).isEmpty();
    }

    @Test
    void liberacaoDoUsoEGravada() {
        Long cupomId = gravar(cupom("LIBERADO").build());
        UsoCupom uso = usos.salvar(UsoCupom.registrar(cupomId, PEDIDO_1, clienteId, new BigDecimal("7.50"), AGORA));
        uso.liberar(AGORA.plusSeconds(3600));

        usos.salvar(uso);
        limparContexto();

        assertThat(usos.findByPedidoId(PEDIDO_1).orElseThrow().getLiberadoEm()).isEqualTo(AGORA.plusSeconds(3600));
    }

    @Test
    void contaSoOsUsosAtivosDoCliente() {
        Long cupomId = gravar(cupom("CONTADO").build());
        Long outroCupomId = gravar(cupom("OUTRO").build());
        usos.salvar(UsoCupom.registrar(cupomId, PEDIDO_1, clienteId, BigDecimal.ONE, AGORA));
        UsoCupom liberado = UsoCupom.registrar(cupomId, PEDIDO_2, clienteId, BigDecimal.ONE, AGORA);
        liberado.liberar(AGORA);
        usos.salvar(liberado);
        usos.salvar(UsoCupom.registrar(cupomId, PEDIDO_3, outroClienteId, BigDecimal.ONE, AGORA));
        limparContexto();

        assertThat(usos.contarUsosAtivos(cupomId, clienteId)).isEqualTo(1);
        assertThat(usos.contarUsosAtivos(cupomId, outroClienteId)).isEqualTo(1);
        assertThat(usos.contarUsosAtivos(outroCupomId, clienteId)).isZero();
    }

    @Test
    void umPedidoSoTemUmUsoDeCupom() {
        Long cupomId = gravar(cupom("UNICO").build());
        Long outroCupomId = gravar(cupom("SEGUNDO").build());
        usos.salvar(UsoCupom.registrar(cupomId, PEDIDO_1, clienteId, BigDecimal.ONE, AGORA));

        assertThatThrownBy(() -> {
            usos.salvar(UsoCupom.registrar(outroCupomId, PEDIDO_1, clienteId, BigDecimal.ONE, AGORA));
            em.flush();
        }).isInstanceOfAny(PersistenceException.class, DataIntegrityViolationException.class);
    }
}
