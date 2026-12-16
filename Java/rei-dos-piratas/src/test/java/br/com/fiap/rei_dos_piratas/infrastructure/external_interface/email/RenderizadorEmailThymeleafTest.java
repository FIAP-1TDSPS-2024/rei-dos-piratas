package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.email;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.gateway.ItemEmail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RenderizadorEmailThymeleafTest {

    private static final String URL_LOJA = "https://loja.rei-dos-piratas.test";
    private static final String CHAVE = "35261145920661000173550010000001231000001234";

    private RenderizadorEmailThymeleaf renderizador;

    /** Mesmos arquivos e o mesmo motor (SpEL) da aplicação, sem subir o contexto. */
    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        renderizador = new RenderizadorEmailThymeleaf(engine, URL_LOJA);
    }

    private List<ItemEmail> itens() {
        return List.of(new ItemEmail("One Piece Vol. 1", 2, new BigDecimal("34.90")),
                new ItemEmail("One Piece Vol. 2", 1, new BigDecimal("1199.70")));
    }

    /** Variáveis mínimas de cada modelo (o contrato está no comentário do topo de cada arquivo). */
    private Map<String, Object> exemplo(TipoEmailEnum tipo) {
        Map<String, Object> v = new HashMap<>();
        v.put("nome", "Monkey D. Luffy");
        switch (tipo) {
            case CONFIRMACAO_EMAIL -> {
                v.put("linkConfirmacao", "https://loja.test/confirmar?t=abc");
                v.put("validadeHoras", 24);
            }
            case CONFIRMACAO_PEDIDO -> {
                v.put("numeroPedido", 10L);
                v.put("itens", itens());
                v.put("valorFrete", new BigDecimal("20.00"));
                v.put("valorTotal", new BigDecimal("1289.50"));
                v.put("formaPagamento", "PIX");
                v.put("linkPedido", "https://loja.test/pedidos/10");
            }
            case ACOMPANHAMENTO_PEDIDO -> {
                v.put("numeroPedido", 10L);
                v.put("situacao", "Enviado");
                v.put("linkPedido", "https://loja.test/pedidos/10");
            }
            case ENTREGA_PEDIDO -> {
                v.put("numeroPedido", 10L);
                v.put("dataEntrega", LocalDate.of(2026, 12, 7));
                v.put("linkPedido", "https://loja.test/pedidos/10");
            }
            case CANCELAMENTO_PEDIDO -> {
                v.put("numeroPedido", 10L);
                v.put("linkPedido", "https://loja.test/pedidos/10");
            }
            case DEVOLUCAO -> {
                v.put("numeroDevolucao", 3L);
                v.put("numeroPedido", 10L);
                v.put("itens", itens());
                v.put("linkDevolucao", "https://loja.test/devolucoes/3");
            }
            case CONFIRMACAO_DEVOLUCAO -> {
                v.put("numeroDevolucao", 3L);
                v.put("numeroPedido", 10L);
                v.put("valorEstorno", new BigDecimal("69.80"));
            }
            case PROMOCAO -> {
                v.put("titulo", "Semana do Chapéu de Palha");
                v.put("mensagem", "Volumes selecionados com desconto.");
                v.put("linkPromocao", "https://loja.test/promocoes/chapeu");
                v.put("linkDescadastro", "https://loja.test/descadastro?t=xyz");
            }
            case NOTA_FISCAL -> {
                v.put("numeroPedido", 10L);
                v.put("numeroNota", 123);
                v.put("serie", 1);
                v.put("chaveAcesso", CHAVE);
            }
            case RECUPERACAO_SENHA -> {
                v.put("linkRedefinicao", "https://loja.test/redefinir?t=abc");
                v.put("validadeMinutos", 30);
            }
        }
        return v;
    }

    @ParameterizedTest
    @EnumSource(TipoEmailEnum.class)
    void todoTipoTemModeloComMarcaSaudacaoERodape(TipoEmailEnum tipo) {
        String html = renderizador.renderizar(tipo, exemplo(tipo));

        assertThat(html).startsWith("<!DOCTYPE html>");
        assertThat(html).contains("Rei dos Piratas");
        assertThat(html).contains("Monkey D. Luffy");
        assertThat(html).contains("href=\"" + URL_LOJA + "\"");
        assertThat(html).doesNotContain(" th:").doesNotContain("xmlns:th").doesNotContain("${");
    }

    @ParameterizedTest
    @EnumSource(TipoEmailEnum.class)
    void contratoDoModeloNaoVaiParaOHtml(TipoEmailEnum tipo) {
        assertThat(renderizador.renderizar(tipo, exemplo(tipo))).doesNotContain("Variáveis:");
    }

    @ParameterizedTest
    @EnumSource(TipoEmailEnum.class)
    void conteudoInformadoEEscapado(TipoEmailEnum tipo) {
        Map<String, Object> variaveis = exemplo(tipo);
        variaveis.put("nome", "<script>alert(1)</script>");

        String html = renderizador.renderizar(tipo, variaveis);

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;");
    }

    @Test
    void confirmacaoDePedidoListaItensEValoresEmReais() {
        String html = renderizador.renderizar(TipoEmailEnum.CONFIRMACAO_PEDIDO, exemplo(TipoEmailEnum.CONFIRMACAO_PEDIDO));

        assertThat(html).contains("One Piece Vol. 1").contains("One Piece Vol. 2");
        assertThat(html).contains("R$ 69,80");
        assertThat(html).contains("R$ 1.199,70");
        assertThat(html).contains("R$ 20,00");
        assertThat(html).contains("R$ 1.289,50");
        assertThat(html).contains("PIX");
        assertThat(html).contains("href=\"https://loja.test/pedidos/10\"");
    }

    @Test
    void confirmacaoDePedidoComCupomMostraODesconto() {
        Map<String, Object> variaveis = exemplo(TipoEmailEnum.CONFIRMACAO_PEDIDO);
        variaveis.put("codigoCupom", "NATAL");
        variaveis.put("valorDesconto", new java.math.BigDecimal("15.00"));

        String html = renderizador.renderizar(TipoEmailEnum.CONFIRMACAO_PEDIDO, variaveis);

        assertThat(html).contains("Desconto (cupom NATAL)").contains("- R$ 15,00");
    }

    @Test
    void confirmacaoDePedidoSemCupomNaoMostraDesconto() {
        String html = renderizador.renderizar(TipoEmailEnum.CONFIRMACAO_PEDIDO, exemplo(TipoEmailEnum.CONFIRMACAO_PEDIDO));

        assertThat(html).doesNotContain("Desconto");
    }

    @Test
    void acompanhamentoMostraORastreioSoQuandoInformado() {
        Map<String, Object> semRastreio = exemplo(TipoEmailEnum.ACOMPANHAMENTO_PEDIDO);
        Map<String, Object> comRastreio = exemplo(TipoEmailEnum.ACOMPANHAMENTO_PEDIDO);
        comRastreio.put("codigoRastreio", "BR123456789BR");
        comRastreio.put("linkRastreio", "https://rastreio.test/BR123456789BR");

        assertThat(renderizador.renderizar(TipoEmailEnum.ACOMPANHAMENTO_PEDIDO, semRastreio))
                .contains("Enviado").doesNotContain("Código de rastreio");
        assertThat(renderizador.renderizar(TipoEmailEnum.ACOMPANHAMENTO_PEDIDO, comRastreio))
                .contains("Código de rastreio").contains("BR123456789BR")
                .contains("href=\"https://rastreio.test/BR123456789BR\"");
    }

    @Test
    void entregaMostraADataNoFormatoBrasileiro() {
        assertThat(renderizador.renderizar(TipoEmailEnum.ENTREGA_PEDIDO, exemplo(TipoEmailEnum.ENTREGA_PEDIDO)))
                .contains("07/12/2026");
    }

    @Test
    void cancelamentoMostraMotivoEEstornoSoQuandoInformados() {
        Map<String, Object> completo = exemplo(TipoEmailEnum.CANCELAMENTO_PEDIDO);
        completo.put("motivo", "Pagamento não confirmado no prazo");
        completo.put("valorEstorno", new BigDecimal("89.90"));

        assertThat(renderizador.renderizar(TipoEmailEnum.CANCELAMENTO_PEDIDO, exemplo(TipoEmailEnum.CANCELAMENTO_PEDIDO)))
                .doesNotContain("Motivo").doesNotContain("estorno de");
        assertThat(renderizador.renderizar(TipoEmailEnum.CANCELAMENTO_PEDIDO, completo))
                .contains("Pagamento não confirmado no prazo").contains("R$ 89,90");
    }

    @Test
    void confirmacaoDeDevolucaoMostraOValorDoEstorno() {
        assertThat(renderizador.renderizar(TipoEmailEnum.CONFIRMACAO_DEVOLUCAO, exemplo(TipoEmailEnum.CONFIRMACAO_DEVOLUCAO)))
                .contains("R$ 69,80").contains("3");
    }

    @Test
    void promocaoTemLinkDeDescadastro() {
        String html = renderizador.renderizar(TipoEmailEnum.PROMOCAO, exemplo(TipoEmailEnum.PROMOCAO));

        assertThat(html).contains("Semana do Chapéu de Palha");
        assertThat(html).contains("href=\"https://loja.test/descadastro?t=xyz\"");
    }

    @Test
    void emailTransacionalNaoTemLinkDeDescadastro() {
        assertThat(renderizador.renderizar(TipoEmailEnum.CONFIRMACAO_PEDIDO, exemplo(TipoEmailEnum.CONFIRMACAO_PEDIDO)))
                .doesNotContain("descadastro");
    }

    @Test
    void notaFiscalMostraNumeroSerieEChaveDeAcesso() {
        String html = renderizador.renderizar(TipoEmailEnum.NOTA_FISCAL, exemplo(TipoEmailEnum.NOTA_FISCAL));

        assertThat(html).contains("123").contains(CHAVE);
    }

    @Test
    void recuperacaoDeSenhaTemLinkEValidade() {
        String html = renderizador.renderizar(TipoEmailEnum.RECUPERACAO_SENHA, exemplo(TipoEmailEnum.RECUPERACAO_SENHA));

        assertThat(html).contains("href=\"https://loja.test/redefinir?t=abc\"").contains("30 minutos");
    }

    @Test
    void confirmacaoDeEmailTemLinkEValidade() {
        String html = renderizador.renderizar(TipoEmailEnum.CONFIRMACAO_EMAIL, exemplo(TipoEmailEnum.CONFIRMACAO_EMAIL));

        assertThat(html).contains("href=\"https://loja.test/confirmar?t=abc\"").contains("24 horas");
    }
}
