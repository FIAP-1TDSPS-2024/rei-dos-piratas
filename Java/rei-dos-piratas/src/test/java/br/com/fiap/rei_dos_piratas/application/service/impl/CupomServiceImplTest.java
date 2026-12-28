package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.GrupoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.RegraCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoRegraCupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.times;

class CupomServiceImplTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T15:00:00Z");
    private static final long FUNCIONARIO_ID = 5L;

    private CupomRepository repository;
    private CatalogoRegraCupomRepository catalogo;
    private GeneroRepository generos;
    private UsuarioAtualService usuarioAtual;
    private CupomServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(CupomRepository.class);
        catalogo = mock(CatalogoRegraCupomRepository.class);
        generos = mock(GeneroRepository.class);
        when(generos.listAll()).thenReturn(List.of(new Genero(1L, "ACAO", "Ação"), new Genero(90L, "ISEKAI", "Isekai")));
        usuarioAtual = mock(UsuarioAtualService.class);
        when(usuarioAtual.identidade()).thenReturn(new IdentidadeConta(TipoConta.FUNCIONARIO, FUNCIONARIO_ID));
        when(repository.salvar(any())).thenAnswer(inv -> {
            Cupom cupom = inv.getArgument(0);
            return cupom.getId() == null ? cupom.toBuilder().id(10L).build() : cupom;
        });
        service = new CupomServiceImpl(repository, catalogo, generos, usuarioAtual,
                Validation.buildDefaultValidatorFactory().getValidator(), Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    /** Como chega do controller: sem id, autor, data de criação nem usos. */
    private static Cupom.CupomBuilder entrada() {
        return Cupom.builder()
                .codigo("bem vindo")
                .descricao("Boas-vindas")
                .alvo(AlvoDescontoEnum.ITENS)
                .tipoDesconto(TipoDescontoEnum.PERCENTUAL)
                .valor(new BigDecimal("10"))
                .validoDe(AGORA)
                .validoAte(AGORA.plus(Duration.ofDays(30)))
                .grupos(List.of(new GrupoRegraCupom(null, 1, List.of(
                        RegraCupom.comValor(CampoRegraCupom.CLIENTE_PEDIDOS_ANTERIORES, OperadorRegraCupom.IGUAL, "0")))));
    }

    private static Cupom gravado(int usos) {
        return entrada().id(3L).usos(usos).ativo(true).funcionarioId(1L).criadoEm(AGORA.minus(Duration.ofDays(5)))
                .build();
    }

    @Test
    void criaAtivoSemUsosEmNomeDoFuncionarioLogado() {
        Cupom criado = service.criar(entrada().usos(7).ativo(false).funcionarioId(99L).criadoEm(Instant.EPOCH).build());

        assertThat(criado.getId()).isEqualTo(10L);
        assertThat(criado.getCodigo()).isEqualTo("BEMVINDO");
        assertThat(criado.isAtivo()).isTrue();
        assertThat(criado.getUsos()).isZero();
        assertThat(criado.getFuncionarioId()).isEqualTo(FUNCIONARIO_ID);
        assertThat(criado.getCriadoEm()).isEqualTo(AGORA);
        assertThat(criado.getGrupos()).hasSize(1);
    }

    @Test
    void criacaoIgnoraIdInformado() {
        service.criar(entrada().id(42L).build());

        verify(repository).salvar(argThat(cupom -> cupom.getId() == null));
    }

    private static Cupom comRegraDeGenero(String valor) {
        return entrada().grupos(List.of(new GrupoRegraCupom(null, 1, List.of(
                RegraCupom.comValor(CampoRegraCupom.PRODUTO_GENERO, OperadorRegraCupom.EM_LISTA, valor))))).build();
    }

    @Test
    void condicaoDeGeneroAceitaSoGenerosCadastrados() {
        assertThat(service.criar(comRegraDeGenero("acao;ISEKAI")).getId()).isEqualTo(10L);

        assertThatThrownBy(() -> service.criar(comRegraDeGenero("ACAO;CULINARIA")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O gênero CULINARIA não está cadastrado.");
        verify(repository, times(1)).salvar(any());
    }

    @Test
    void criacaoSoPorFuncionario() {
        when(usuarioAtual.identidade()).thenReturn(new IdentidadeConta(TipoConta.CLIENTE, 8L));

        assertThatThrownBy(() -> service.criar(entrada().build()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Só funcionários cadastram cupons.");
        verify(repository, never()).salvar(any());
    }

    @Test
    void criacaoComViolacoesNaoGravaEListaOsErrosPorCampo() {
        assertThatThrownBy(() -> service.criar(entrada().valor(new BigDecimal("150")).validoAte(AGORA).build()))
                .isInstanceOfSatisfying(ValidacaoException.class, e -> assertThat(e.getErros())
                        .containsEntry("percentualAte100", "O desconto percentual deve ser de até 100%")
                        .containsEntry("periodoValido", "O fim da validade deve ser depois do início"));
        verify(repository, never()).salvar(any());
    }

    @Test
    void codigoRepetidoSobeDoRepositorio() {
        doThrow(new UniqueKeyDuplicatedException("Já existe um cupom com esse código.")).when(repository).salvar(any());

        assertThatThrownBy(() -> service.criar(entrada().build()))
                .isInstanceOf(UniqueKeyDuplicatedException.class);
    }

    @Test
    void buscaInexistenteVira404() {
        when(repository.findById(3L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.buscar(3L))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Cupom 3 não encontrado.");
    }

    @Test
    void listaDoRepositorio() {
        Page<Cupom> pagina = new Page<>(1, 0, List.of(gravado(0)));
        when(repository.listar(0, 20)).thenReturn(pagina);

        assertThat(service.listar(0, 20)).isSameAs(pagina);
    }

    @Test
    void edicaoDeCupomSemUsoTrocaOsDadosEMantemAutorECriacao() {
        when(repository.findById(3L)).thenReturn(gravado(0));

        Cupom editado = service.atualizar(3L, entrada().valor(new BigDecimal("15")).build());

        assertThat(editado.getId()).isEqualTo(3L);
        assertThat(editado.getValor()).isEqualByComparingTo("15");
        assertThat(editado.getFuncionarioId()).isEqualTo(1L);
        assertThat(editado.getCriadoEm()).isEqualTo(AGORA.minus(Duration.ofDays(5)));
        verify(repository).salvar(argThat(cupom -> cupom.getId() == 3L));
    }

    @Test
    void edicaoDeCupomUsadoRecusaTrocarODesconto() {
        when(repository.findById(3L)).thenReturn(gravado(2));

        assertThatThrownBy(() -> service.atualizar(3L, entrada().valor(new BigDecimal("15")).build()))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(repository, never()).salvar(any());
    }

    @Test
    void edicaoDeCupomUsadoAceitaMudarOFimDaValidade() {
        when(repository.findById(3L)).thenReturn(gravado(2));

        Cupom editado = service.atualizar(3L, entrada().validoAte(AGORA.plus(Duration.ofDays(90))).build());

        assertThat(editado.getValidoAte()).isEqualTo(AGORA.plus(Duration.ofDays(90)));
        assertThat(editado.getUsos()).isEqualTo(2);
    }

    @Test
    void limiteAbaixoDosUsosJaFeitosERecusado() {
        when(repository.findById(3L)).thenReturn(gravado(5));

        assertThatThrownBy(() -> service.atualizar(3L, entrada().limiteUsos(4).build()))
                .isInstanceOfSatisfying(ValidacaoException.class, e -> assertThat(e.getErros())
                        .containsEntry("usosDentroDoLimite", "Os usos do cupom não podem passar do limite"));
    }

    @Test
    void edicaoDeInexistenteVira404() {
        when(repository.findById(3L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.atualizar(3L, entrada().build())).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void desativarEReativarGravamASituacao() {
        when(repository.findById(3L)).thenReturn(gravado(1));

        assertThat(service.desativar(3L).isAtivo()).isFalse();

        when(repository.findById(3L)).thenReturn(gravado(1).toBuilder().ativo(false).build());
        assertThat(service.reativar(3L).isAtivo()).isTrue();
        verify(repository, times(2)).salvar(any());
    }

    @Test
    void desativarDeNovoNaoMudaNada() {
        when(repository.findById(3L)).thenReturn(gravado(1).toBuilder().ativo(false).build());

        assertThat(service.desativar(3L).isAtivo()).isFalse();
    }

    @Test
    void catalogoVemDoRepositorio() {
        CatalogoRegrasCupom esperado = new CatalogoRegrasCupom(List.of(), List.of(), List.of());
        when(catalogo.carregar()).thenReturn(esperado);

        assertThat(service.catalogo()).isSameAs(esperado);
    }
}
