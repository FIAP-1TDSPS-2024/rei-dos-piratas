package br.com.fiap.rei_dos_piratas.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PermissoesIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper mapper;
    @Autowired br.com.fiap.rei_dos_piratas.infrastructure.security.UsuarioDetailsService usuarios;
    @Autowired br.com.fiap.rei_dos_piratas.infrastructure.security.JwtUtil jwt;
    // O S3 nunca é chamado nos testes: a imagem do produto "já foi enviada" e a URL de upload é fixa
    @org.springframework.boot.test.mock.mockito.MockBean br.com.fiap.rei_dos_piratas.domain.gateway.GatewayArquivo gatewayArquivo;
    private String token;

    /** Perfil fiscal criado pela migration (todo produto precisa de um). */
    private long perfilFiscalShopee() {
        return ((Number) em.createNativeQuery("SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'")
                .getSingleResult()).longValue();
    }

    @BeforeEach
    void loginAdminDaMigracao() throws Exception {
        org.mockito.Mockito.when(gatewayArquivo.existe(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        org.mockito.Mockito.when(gatewayArquivo.gerarUrlPreAssinadaUpload(org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new java.net.URL("https://bucket-teste.s3.amazonaws.com/upload?X-Amz-Signature=teste"));
        org.mockito.Mockito.when(gatewayArquivo.dimensoesDaImagem(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(java.util.Optional.of(new br.com.fiap.rei_dos_piratas.domain.entity.DimensoesImagem(500, 500)));
        // Mantem a conta e o perfil reais da migracao; troca apenas a senha na transacao do teste.
        em.createNativeQuery("UPDATE FUNCIONARIOS SET senha = :senha WHERE id = 1")
                .setParameter("senha", encoder.encode("SenhaSegura123")).executeUpdate();
        em.clear();
        var resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@reidospiratas.com.br\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        token = mapper.readTree(resposta).get("token").asText();
    }

    @Test
    void loginClientePreservaPermissoesEBloqueiaOperacoesAdministrativas() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_roles", "nome_completo":"Cliente Permissoes", "email":"cliente-roles@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"M",
                 "cpf":"52998224725", "celular":"11987654321"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        var resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"cliente-roles@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String clienteToken = mapper.readTree(resposta).get("token").asText();
        em.flush();
        em.clear();
        var usuario = usuarios.loadUserByIdentidade(jwt.extractIdentidade(clienteToken));
        assertThat(usuario.getAuthorities()).extracting(org.springframework.security.core.GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_CARRINHO_MANAGE", "ROLE_ENDERECO_MANAGE", "ROLE_PEDIDO_READ",
                        "ROLE_PEDIDO_CREATE", "ROLE_PEDIDO_PAGAMENTO", "ROLE_PEDIDO_CANCEL");
        mvc.perform(get("/carrinho").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isOk());
        mvc.perform(get("/enderecos").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isNoContent());
        mvc.perform(get("/pedidos").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(post("/produtos").header("Authorization", "Bearer " + clienteToken)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/funcionarios").header("Authorization", "Bearer " + clienteToken)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/pedidos/status/PREPARANDO_ENVIO").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/produtos/novo").cookie(new Cookie("jwt_token", clienteToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/produtos/series/editar").cookie(new Cookie("jwt_token", clienteToken)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/produtos/series").header("Authorization", "Bearer " + clienteToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Naruto\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/pedidos").cookie(new Cookie("jwt_token", clienteToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void cartoesSalvosSaoConsultadosPeloClienteENaoPorFuncionarios() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_cartoes", "nome_completo":"Cliente Cartoes", "email":"cliente-cartoes@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"M",
                 "cpf":"52998224725", "celular":"11987654321"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        var resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"cliente-cartoes@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String clienteToken = mapper.readTree(resposta).get("token").asText();

        mvc.perform(get("/cartoes").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        // Admin (funcionario) nao tem cartoes salvos: bloqueado pela permissao, nao chega ao servico
        mvc.perform(get("/cartoes").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/cartoes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void areaDoClienteNaWebEhSoDoClienteENaoDoFuncionario() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_web", "nome_completo":"Cliente Web", "email":"cliente-web@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"M",
                 "cpf":"52998224725", "celular":"11987654321"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        var resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"cliente-web@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String clienteToken = mapper.readTree(resposta).get("token").asText();

        mvc.perform(get("/web/conta/carrinho").cookie(new Cookie("jwt_token", clienteToken)))
                .andExpect(status().isOk());
        // Funcionário não tem carrinho nem pedidos próprios: bloqueado pela permissão
        mvc.perform(get("/web/conta/carrinho").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/conta/carrinho").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection());
        // Painel de devoluções é do funcionário
        mvc.perform(get("/web/devolucoes").cookie(new Cookie("jwt_token", clienteToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/devolucoes").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isOk());
    }

    @Test
    void serieECadastradaPorFuncionarioEOPutAntigoNaoAApaga() throws Exception {
        String corpo = "{%s \"nome\":\"Produto Com Serie Pela Api\", \"descricao\":\"Descrição do produto da API\", \"autor\":\"Autor Teste\","
                + "\"categoria\":\"DRAMA\", \"endereco_imagem\":\"produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.png\", \"preco\":20.00,"
                + "\"preco_original\":25.00, \"estoque\":3, \"peso\":0.3, \"condicao\":\"NOVO\", \"informacao_fiscal_id\":" + perfilFiscalShopee() + "}";
        String serie = "{\"nome\":\"Série Teste\"}";
        mvc.perform(post("/produtos/series").contentType(MediaType.APPLICATION_JSON).content(serie)).andExpect(status().isUnauthorized());
        mvc.perform(get("/web/produtos/series/editar").cookie(new Cookie("jwt_token", token))).andExpect(status().isOk());
        long serieId = mapper.readTree(mvc.perform(post("/produtos/series").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(serie)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/produtos/series")).andExpect(status().isOk());

        long id = mapper.readTree(mvc.perform(post("/produtos").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.formatted("\"funcionario_id\":1, \"serie_id\":" + serieId + ", \"numero_volume\":2,")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.serie.nome").value("Série Teste"))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        em.flush();
        em.clear();

        mvc.perform(put("/produtos").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.formatted("\"id\":" + id + ",")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serie.id").value(serieId)).andExpect(jsonPath("$.numero_volume").value(2));
        em.flush();
        em.clear();
        mvc.perform(put("/produtos").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.formatted("\"id\":" + id + ", \"serie_id\":0,")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serie").isEmpty()).andExpect(jsonPath("$.numero_volume").isEmpty());
    }

    @Test
    void edicaoPelaApiUsaOPerfilFiscalInformadoEMantemQuemCadastrou() throws Exception {
        String corpo = """
                {%s"nome":"Produto Editado Pela Api", "descricao":"Descrição do produto da API", "autor":"Autor Teste",
                 "categoria":"DRAMA", "endereco_imagem":"produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.png",
                 "preco":20.00, "preco_original":25.00, "estoque":3, "peso":0.3, "condicao":"NOVO", %s "informacao_fiscal_id":%d}
                """;
        var criado = mapper.readTree(mvc.perform(post("/produtos").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.formatted("", "\"funcionario_id\":1,", perfilFiscalShopee())))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long id = criado.get("id").asLong();
        em.flush();
        em.clear();

        mvc.perform(put("/produtos").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.formatted("\"id\":" + id + ",", "\"ativo\":false,", perfilFiscalShopee())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.informacao_fiscal_id").value(perfilFiscalShopee()))
                .andExpect(jsonPath("$.ativo").value(true));

        em.flush();
        em.clear();
        assertThat(em.createNativeQuery("SELECT funcionario_id FROM PRODUTOS WHERE id = " + id).getSingleResult())
                .hasToString("1");
    }

    /** O cadastro com senha nasce pendente; nestes cenarios o cliente ja abriu o link do e-mail. */
    private void confirmarEmailDosClientesCadastrados() {
        em.createNativeQuery("UPDATE CLIENTES SET email_confirmado_em = CURRENT_TIMESTAMP WHERE email_confirmado_em IS NULL")
                .executeUpdate();
    }

    @Test
    void confirmacaoDeEmailEhPublicaEOReenvioWebExigeCsrf() throws Exception {
        mvc.perform(get("/web/cadastro/confirmar").param("token", "link-inventado").accept(MediaType.TEXT_HTML))
                .andExpect(redirectedUrl("/web/cadastro/confirmacao?link=invalido"));
        mvc.perform(get("/web/cadastro/confirmacao").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk());
        mvc.perform(post("/web/cadastro/confirmacao/reenviar").param("email", "ninguem@example.com"))
                .andExpect(status().isForbidden());
        // CSRF real (o csrf() do spring-security-test troca o repositorio do filtro e afeta os outros testes)
        var csrfResponse = mvc.perform(get("/web/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        var csrfData = mapper.readTree(csrfResponse.getContentAsString());
        mvc.perform(post("/web/cadastro/confirmacao/reenviar").param("email", "ninguem@example.com")
                        .cookie(csrfResponse.getCookie("XSRF-TOKEN"))
                        .param(csrfData.get("parameterName").asText(), csrfData.get("token").asText()))
                .andExpect(redirectedUrl("/web/cadastro/confirmacao?reenviado"));
        mvc.perform(post("/auth/confirmacao-email/reenviar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ninguem@example.com\"}"))
                .andExpect(status().isAccepted());
    }

    @Test
    void esqueciMinhaSenhaEhPublicoEOsPostsWebExigemCsrf() throws Exception {
        mvc.perform(get("/web/senha/esqueci").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk());
        mvc.perform(get("/web/senha/redefinir").param("token", "link-inventado").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("O link é inválido ou expirou")));
        mvc.perform(post("/web/senha/esqueci").param("email", "ninguem@example.com"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/web/senha/redefinir").param("token", "link-inventado")
                        .param("senha", "SenhaNova123").param("confirmacao", "SenhaNova123"))
                .andExpect(status().isForbidden());
        // CSRF real (o csrf() do spring-security-test troca o repositorio do filtro e afeta os outros testes)
        var csrfResponse = mvc.perform(get("/web/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        var csrfData = mapper.readTree(csrfResponse.getContentAsString());
        mvc.perform(post("/web/senha/esqueci").param("email", "ninguem@example.com")
                        .cookie(csrfResponse.getCookie("XSRF-TOKEN"))
                        .param(csrfData.get("parameterName").asText(), csrfData.get("token").asText()))
                .andExpect(redirectedUrl("/web/senha/esqueci?enviado"));
        mvc.perform(post("/web/senha/redefinir").param("token", "link-inventado")
                        .param("senha", "SenhaNova123").param("confirmacao", "SenhaNova123")
                        .cookie(csrfResponse.getCookie("XSRF-TOKEN"))
                        .param(csrfData.get("parameterName").asText(), csrfData.get("token").asText()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("O link é inválido ou expirou")));
        mvc.perform(post("/auth/senha/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ninguem@example.com\"}"))
                .andExpect(status().isAccepted());
        mvc.perform(post("/auth/senha/redefinir").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"link-inventado\",\"senha\":\"SenhaNova123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void clienteComEmailPendenteNaoEntraPelaApi() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_pendente", "nome_completo":"Cliente Pendente", "email":"pendente@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"M",
                 "cpf":"52998224725", "celular":"11987654321"}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotExist());
        em.flush();
        em.clear();

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pendente@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void paginaDeCadastroWebEhPublicaSemAbrirAAreaDoCliente() throws Exception {
        mvc.perform(get("/web/cadastro").accept(MediaType.TEXT_HTML)).andExpect(status().isOk());
        mvc.perform(get("/web/conta/pedidos").accept(MediaType.TEXT_HTML)).andExpect(status().is3xxRedirection());
    }

    @Test
    void inicioDoLoginComGoogleRedirecionaComStatePkceENonceSemAbrirSessao() throws Exception {
        var resultado = mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection()).andReturn();

        String destino = resultado.getResponse().getRedirectedUrl();
        assertThat(destino).startsWith("https://accounts.google.com/o/oauth2/v2/auth?")
                .contains("response_type=code", "client_id=client-id-teste", "state=", "nonce=",
                        "code_challenge=", "code_challenge_method=S256", "openid", "email", "profile",
                        "redirect_uri=http://localhost/login/oauth2/code/google");
        assertThat(resultado.getResponse().getHeaders("Set-Cookie"))
                .anySatisfy(c -> assertThat(c).startsWith("oauth2_autorizacao=")
                        .contains("HttpOnly", "SameSite=Lax", "Path=/login/oauth2/code/"));
        // Sem HttpSession: o pedido de autorizacao fica no cookie assinado (varias instancias, sem afinidade).
        assertThat(resultado.getRequest().getSession(false)).isNull();
    }

    @Test
    void retornoDoGoogleSemPedidoDeAutorizacaoVoltaParaOLoginSemAutenticar() throws Exception {
        var resultado = mvc.perform(get("/login/oauth2/code/google").param("code", "codigo").param("state", "forjado"))
                .andExpect(redirectedUrl("/web/login?google=falha")).andReturn();

        assertThat(resultado.getResponse().getHeaders("Set-Cookie")).noneMatch(c -> c.startsWith("jwt_token="));
        assertThat(resultado.getRequest().getSession(false)).isNull();
    }

    @Test
    void etapasWebDoLoginComGoogleSaoPublicasEOsEnviosExigemCsrf() throws Exception {
        // Publicas: sem login pendente o proprio controller manda de volta ao login com o aviso de expirado.
        mvc.perform(get("/web/cadastro/google").accept(MediaType.TEXT_HTML))
                .andExpect(redirectedUrl("/web/login?google=expirado"));
        mvc.perform(get("/web/login/google/vincular").accept(MediaType.TEXT_HTML))
                .andExpect(redirectedUrl("/web/login?google=expirado"));
        mvc.perform(get("/web/login/google/concluido").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk());
        mvc.perform(post("/web/cadastro/google").param("userName", "x"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/web/login/google/vincular").param("senha", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginComGoogleNaoMudaARespostaDaApiSemAutenticacao() throws Exception {
        mvc.perform(get("/carrinho").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
        // Sem a pagina de login gerada pelo Spring: o login web continua sendo /web/login.
        mvc.perform(get("/login").accept(MediaType.TEXT_HTML)).andExpect(status().isUnauthorized());
        mvc.perform(get("/web/login").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/oauth2/authorization/google")));
    }

    @Test
    void webhookDeRastreioNaoEhMaisPublicoPorqueOsEventosChegamPelaFila() throws Exception {
        // Corpo assinado como o Melhor Envio assina (Base64 do HMAC-SHA256 com o ME_SECRET dos testes)
        String corpo = """
                {"event":"order.posted","data":{"id":"123e4567-e89b-12d3-a456-426614174099","status":"posted"}}
                """;
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec("teste-secret".getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
        String assinatura = java.util.Base64.getEncoder()
                .encodeToString(mac.doFinal(corpo.getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        mvc.perform(post("/rastreio/webhook").header("x-me-signature", assinatura)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void consultaDeCepDaAreaDoClienteNaoEhAbertaAAnonimoNemAFuncionario() throws Exception {
        mvc.perform(get("/web/conta/cep/01001000").accept(MediaType.TEXT_HTML)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/web/conta/cep/01001000").cookie(new Cookie("jwt_token", token))).andExpect(status().isForbidden());
    }

    @Test
    void urlDeUploadDeImagemNaWebEhSoDeQuemCadastraProduto() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_upload", "nome_completo":"Cliente Upload", "email":"cliente-upload@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"F",
                 "cpf":"11144477735", "celular":"11987654322"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        String clienteToken = mapper.readTree(mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente-upload@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();

        // Cliente logado, com CSRF válido: o 403 vem da permissão, não do CSRF
        Cookie cliente = new Cookie("jwt_token", clienteToken);
        var csrfCliente = mvc.perform(get("/web/auth/csrf").cookie(cliente)).andReturn().getResponse();
        var dadosCliente = mapper.readTree(csrfCliente.getContentAsString());
        mvc.perform(post("/web/produtos/imagem/upload-url").cookie(cliente, csrfCliente.getCookie("XSRF-TOKEN"))
                        .header(dadosCliente.get("headerName").asText(), dadosCliente.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content_type\":\"image/png\"}"))
                .andExpect(status().isForbidden());
        // Consulta da nota fiscal no emissor: só funcionário com PEDIDO_WRITE
        mvc.perform(post("/web/pedidos/1/nota-fiscal/consultar").cookie(cliente, csrfCliente.getCookie("XSRF-TOKEN"))
                        .header(dadosCliente.get("headerName").asText(), dadosCliente.get("token").asText()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/web/pedidos/1/nota-fiscal/cancelar").cookie(cliente, csrfCliente.getCookie("XSRF-TOKEN"))
                        .header(dadosCliente.get("headerName").asText(), dadosCliente.get("token").asText()))
                .andExpect(status().isForbidden());

        Cookie admin = new Cookie("jwt_token", token);
        var csrfAdmin = mvc.perform(get("/web/auth/csrf").cookie(admin)).andReturn().getResponse();
        var dadosAdmin = mapper.readTree(csrfAdmin.getContentAsString());
        mvc.perform(post("/web/produtos/imagem/upload-url").cookie(admin, csrfAdmin.getCookie("XSRF-TOKEN"))
                        .header(dadosAdmin.get("headerName").asText(), dadosAdmin.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content_type\":\"image/png\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value(org.hamcrest.Matchers.startsWith("produtos/")));

        // Na API, o mesmo vale para quem não tem PRODUTO_WRITE
        mvc.perform(post("/produtos/imagem/upload").header("Authorization", "Bearer " + clienteToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content_type\":\"image/png\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void produtosDesativadosEReativacaoSaoSoDeQuemCadastraProduto() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_reativa", "nome_completo":"Cliente Reativa", "email":"cliente-reativa@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"M",
                 "cpf":"39053344705", "celular":"11987654323"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        String clienteToken = mapper.readTree(mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente-reativa@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();

        // API: a lista de desativados não é pública como o resto de GET /produtos
        mvc.perform(get("/produtos/desativados")).andExpect(status().is4xxClientError());
        // Pesquisa e gêneros são públicos, como a vitrine
        mvc.perform(get("/produtos").param("busca", "termo inexistente")).andExpect(status().isNoContent());
        mvc.perform(get("/produtos/generos")).andExpect(status().isOk());
        mvc.perform(get("/produtos/autores").param("busca", "od")).andExpect(status().isOk());
        mvc.perform(get("/produtos/sugestoes").param("busca", "na")).andExpect(status().isOk());
        // Cadastro de gêneros (API e painel) é de quem cadastra produto
        for (String metodo : java.util.List.of("POST", "PUT")) {
            String rota = metodo.equals("POST") ? "/produtos/generos" : "/produtos/generos/ACAO";
            mvc.perform(request(org.springframework.http.HttpMethod.valueOf(metodo), rota).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nome\":\"Invasão\"}")).andExpect(status().isUnauthorized());
            mvc.perform(request(org.springframework.http.HttpMethod.valueOf(metodo), rota).contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + clienteToken).content("{\"nome\":\"Invasão\"}")).andExpect(status().isForbidden());
        }
        mvc.perform(post("/produtos/generos").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Isekai Teste\"}")).andExpect(status().isCreated());
        mvc.perform(get("/web/produtos/generos/editar").cookie(new Cookie("jwt_token", clienteToken))).andExpect(status().isForbidden());
        mvc.perform(get("/web/produtos/generos/editar").cookie(new Cookie("jwt_token", token))).andExpect(status().isOk());
        // Estoque: a tela e a API são de quem cadastra produto; anônimo não entra
        String telaEstoque = "/web/produtos/estoque/editar";
        mvc.perform(get(telaEstoque).accept(MediaType.TEXT_HTML)).andExpect(redirectedUrl("/web/login"));
        mvc.perform(get(telaEstoque).cookie(new Cookie("jwt_token", clienteToken))).andExpect(status().isForbidden());
        mvc.perform(get(telaEstoque).param("produto", "1").cookie(new Cookie("jwt_token", clienteToken))).andExpect(status().isForbidden());
        mvc.perform(get(telaEstoque).cookie(new Cookie("jwt_token", token))).andExpect(status().isOk())
                .andExpect(view().name("produtos-estoque"));
        mvc.perform(post(telaEstoque).param("produtoId", "1").param("ajuste", "1").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isForbidden()); // sem CSRF
        String mudanca = "{\"produto_id\":999999,\"ajuste\":1}";
        mvc.perform(put("/produtos/estoque").contentType(MediaType.APPLICATION_JSON).content(mudanca)).andExpect(status().isUnauthorized());
        mvc.perform(put("/produtos/estoque").header("Authorization", "Bearer " + clienteToken)
                .contentType(MediaType.APPLICATION_JSON).content(mudanca)).andExpect(status().isForbidden());
        mvc.perform(put("/produtos/estoque").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(mudanca)).andExpect(status().isNotFound());
        mvc.perform(post("/web/produtos/generos/editar").param("nome", "Sem Csrf").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/produtos/desativados").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/produtos/desativados").header("Authorization", "Bearer " + token))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(put("/produtos/999999/reativar").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());

        // Web: lista e POST de reativar só para PRODUTO_WRITE (cliente com CSRF válido leva 403 da permissão)
        Cookie cliente = new Cookie("jwt_token", clienteToken);
        mvc.perform(get("/web/produtos/desativados").cookie(cliente)).andExpect(status().isForbidden());
        var csrfCliente = mvc.perform(get("/web/auth/csrf").cookie(cliente)).andReturn().getResponse();
        var dadosCliente = mapper.readTree(csrfCliente.getContentAsString());
        mvc.perform(post("/web/produtos/999999/reativar").cookie(cliente, csrfCliente.getCookie("XSRF-TOKEN"))
                        .header(dadosCliente.get("headerName").asText(), dadosCliente.get("token").asText()))
                .andExpect(status().isForbidden());

        Cookie admin = new Cookie("jwt_token", token);
        mvc.perform(get("/web/produtos/desativados").cookie(admin)).andExpect(status().isOk())
                .andExpect(view().name("produtos-desativados"));
        var csrfAdmin = mvc.perform(get("/web/auth/csrf").cookie(admin)).andReturn().getResponse();
        var dadosAdmin = mapper.readTree(csrfAdmin.getContentAsString());
        mvc.perform(post("/web/produtos/999999/reativar").cookie(admin, csrfAdmin.getCookie("XSRF-TOKEN"))
                        .header(dadosAdmin.get("headerName").asText(), dadosAdmin.get("token").asText()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/produtos/desativados"));
    }

    @Test
    void perfisFiscaisSaoSoDeQuemCadastraProduto() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_fiscal", "nome_completo":"Cliente Fiscal", "email":"cliente-fiscal@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"F",
                 "cpf":"15350946056", "celular":"11987654324"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        String clienteToken = mapper.readTree(mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente-fiscal@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();

        // API
        mvc.perform(get("/informacoes-fiscais")).andExpect(status().is4xxClientError());
        mvc.perform(get("/informacoes-fiscais").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/informacoes-fiscais/catalogo").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/informacoes-fiscais/" + perfilFiscalShopee()).header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/informacoes-fiscais").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/informacoes-fiscais/catalogo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Painel web
        mvc.perform(get("/web/informacoes-fiscais").cookie(new Cookie("jwt_token", clienteToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/informacoes-fiscais").accept(MediaType.TEXT_HTML)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/web/informacoes-fiscais").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isOk());
    }

    @Test
    void cuponsSaoDosPerfisDeFuncionario() {
        @SuppressWarnings("unchecked")
        java.util.List<String> perfis = em.createNativeQuery("""
                SELECT p.nome FROM PERFIL_ROLES pr JOIN PERFIS p ON p.id = pr.perfil_id JOIN ROLES r ON r.id = pr.role_id
                WHERE r.nome = 'CUPOM_WRITE' ORDER BY p.nome""").getResultList();

        org.assertj.core.api.Assertions.assertThat(perfis).containsExactly("ADMIN", "USER");
    }

    @Test
    void cuponsSaoSoDeQuemTemCupomWrite() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_cupom", "nome_completo":"Cliente Cupom", "email":"cliente-cupom@example.com",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"F",
                 "cpf":"39053344705", "celular":"11987654325"}
                """))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        String clienteToken = mapper.readTree(mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente-cupom@example.com\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();
        String corpo = """
                {"codigo":"PERMISSAO10", "alvo":"ITENS", "tipo_desconto":"PERCENTUAL", "valor":10,
                 "valido_de":"2026-12-01T03:00:00Z", "valido_ate":"2027-01-01T03:00:00Z"}
                """;

        // API
        mvc.perform(get("/cupons")).andExpect(status().is4xxClientError());
        mvc.perform(get("/cupons").header("Authorization", "Bearer " + clienteToken)).andExpect(status().isForbidden());
        mvc.perform(get("/cupons/catalogo").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/cupons").header("Authorization", "Bearer " + clienteToken)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isForbidden());
        mvc.perform(get("/cupons/catalogo").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(post("/cupons").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("PERMISSAO10"));
        mvc.perform(get("/cupons").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        // Painel web
        mvc.perform(get("/web/cupons").cookie(new Cookie("jwt_token", clienteToken))).andExpect(status().isForbidden());
        mvc.perform(get("/web/cupons").accept(MediaType.TEXT_HTML)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/web/cupons").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PERMISSAO10")));
        mvc.perform(get("/web/cupons/novo").cookie(new Cookie("jwt_token", token))).andExpect(status().isOk());
    }

    @Test
    void visualizacaoPublicaDeImagemSoAceitaImagensDeProduto() throws Exception {
        mvc.perform(get("/produtos/imagem/visualizar").param("key", "financeiro/relatorio.pdf"))
                .andExpect(status().isBadRequest());

        // Sem IMAGENS_URL_BASE: endereço do próprio bucket, na região configurada
        String chave = "produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.jpg";
        mvc.perform(get("/produtos/imagem/visualizar").param("key", chave))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        ".*https://bucket-teste[.]s3[.][a-z0-9-]+[.]amazonaws[.]com/" + chave + "\".*")));
    }

    @Test
    void adminCriaProdutoEConsultaPedidosNaApi() throws Exception {
        mvc.perform(post("/produtos").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(("""
                {"nome":"One Piece Volume Teste", "descricao":"Manga para teste de permissoes",
                 "autor":"Eiichiro Oda", "categoria":"AVENTURA", "preco":29.90,
                 "endereco_imagem":"produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.jpg", "preco_original":29.90, "estoque":10, "altura":20, "largura":14, "profundidade":2, "peso":0.3,
                 "condicao":"NOVO", "funcionario_id":1, "informacao_fiscal_id":%d}
                """).formatted(perfilFiscalShopee())))
                .andExpect(status().isCreated());
        mvc.perform(get("/pedidos/status/PREPARANDO_ENVIO").header("Authorization", "Bearer " + token))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    void adminAcessaFormulariosCriaProdutoEConsultaPedidosNaWeb() throws Exception {
        Cookie cookie = new Cookie("jwt_token", token);
        mvc.perform(get("/web/produtos/novo").cookie(cookie)).andExpect(status().isOk())
                .andExpect(view().name("produto-form"));
        var csrfResponse = mvc.perform(get("/web/auth/csrf").cookie(cookie)).andExpect(status().isOk())
                .andReturn().getResponse();
        var csrfData = mapper.readTree(csrfResponse.getContentAsString());
        mvc.perform(post("/web/produtos/save").cookie(cookie, csrfResponse.getCookie("XSRF-TOKEN"))
                .header(csrfData.get("headerName").asText(), csrfData.get("token").asText())
                .param("nome", "One Piece Volume Web").param("descricao", "Manga para teste de permissoes")
                .param("autor", "Eiichiro Oda").param("categoria", "AVENTURA")
                .param("enderecoImagem", "produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.jpg").param("precoOriginal", "29.90").param("preco", "29.90").param("estoque", "10").param("condicao", "NOVO")
                .param("altura", "20").param("largura", "14").param("profundidade", "2").param("peso", "0.3")
                .param("informacaoFiscalId", String.valueOf(perfilFiscalShopee())))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/web/produtos"))
                .andExpect(flash().attributeExists("successMessage"));
        assertThat(((Number) em.createNativeQuery("SELECT COUNT(*) FROM PRODUTOS WHERE nome = 'One Piece Volume Web'")
                .getSingleResult()).intValue()).isEqualTo(1);
        mvc.perform(get("/web/pedidos").cookie(cookie)).andExpect(status().isOk())
                .andExpect(view().name("pedidos"));
    }

    @Test
    void negacaoDeAcessoNoControllerRetorna403EmVezDe500() throws Exception {
        var controller = org.mockito.Mockito.mock(
                br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController.class);
        org.mockito.Mockito.when(controller.create(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("Acesso negado"));
        var isolado = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                new br.com.fiap.rei_dos_piratas.infrastructure.api_rest.ProdutoRestController(controller))
                .setControllerAdvice(new br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler()).build();
        isolado.perform(post("/produtos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Acesso negado"));
    }

    @Test
    void alteracaoDePerfilRevogaPermissoesMesmoComTokenJaEmitido() throws Exception {
        em.createNativeQuery("UPDATE FUNCIONARIOS SET perfil_id = (SELECT id FROM PERFIS WHERE nome = 'CLIENT') WHERE id = 1")
                .executeUpdate();
        em.clear();
        mvc.perform(post("/produtos").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/produtos/novo").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/web/pedidos").cookie(new Cookie("jwt_token", token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/pedidos/status/PREPARANDO_ENVIO"))
                .andExpect(status().isUnauthorized());
    }

    /** Outro cliente (id 9800) com um pedido e uma devolução, que o cliente logado não pode ver. */
    private void dadosDeOutroCliente() {
        em.createNativeQuery("INSERT INTO CARRINHOS (id) VALUES (9800)").executeUpdate();
        em.createNativeQuery("""
                INSERT INTO CLIENTES (id, user_name, nome_completo, email, senha, usuario_ativo,
                    data_cadastro, perfil_id, data_nascimento, sexo, cpf, celular, carrinho_id)
                VALUES (9800, 'outro_cliente', 'Outro Cliente', 'outro-cliente@example.com', 'x', true,
                    CURRENT_DATE, (SELECT id FROM PERFIS WHERE nome = 'CLIENT'), '1990-01-01', 'F', '11144477735', '11912345678', 9800)
                """).executeUpdate();
        em.createNativeQuery("""
                INSERT INTO PEDIDOS (id, data_pedido, valor_total, valor_frete, status, cliente_id, endereco_entrega_id)
                VALUES (9800, CURRENT_DATE, 29.90, 10, 'ENTREGUE', 9800, (SELECT MIN(id) FROM ENDERECO))
                """).executeUpdate();
        em.createNativeQuery("""
                INSERT INTO DEVOLUCOES (id, pedido_id, motivo, motivo_devolucao_id, data_solicitacao, status)
                VALUES (9800, 9800, 'ARREPENDIMENTO',
                    (SELECT id FROM MOTIVOS_DEVOLUCAO WHERE codigo = 'ARREPENDIMENTO'), CURRENT_DATE, 'EM_ANALISE')
                """).executeUpdate();
        em.flush();
        em.clear();
    }

    private String loginClienteNovo(String userName, String email) throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"%s", "nome_completo":"Cliente Curioso", "email":"%s",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"M",
                 "cpf":"52998224725", "celular":"11987654321"}
                """.formatted(userName, email)))
                .andExpect(status().isCreated());
        confirmarEmailDosClientesCadastrados();
        em.flush();
        em.clear();
        var resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(resposta).get("token").asText();
    }

    @Test
    void clienteNaoListaNemConsultaDadosDeOutrosClientes() throws Exception {
        dadosDeOutroCliente();
        String clienteToken = loginClienteNovo("cliente_curioso", "cliente-curioso@example.com");
        Long proprioId = ((Number) em.createNativeQuery(
                "SELECT id FROM CLIENTES WHERE email = 'cliente-curioso@example.com'").getSingleResult()).longValue();

        mvc.perform(get("/clientes").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        // Não revela se o id existe: mesma resposta de id inexistente
        mvc.perform(get("/clientes/9800").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isNotFound())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("outro-cliente@example.com"))));
        // O próprio cadastro continua acessível
        mvc.perform(get("/clientes/" + proprioId).header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente-curioso@example.com"));
    }

    @Test
    void funcionarioComFuncionarioReadListaEConsultaClientes() throws Exception {
        dadosDeOutroCliente();

        mvc.perform(get("/clientes").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/clientes/9800").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("outro-cliente@example.com"));
    }

    @Test
    void clienteNaoListaNemConsultaFuncionarios() throws Exception {
        String clienteToken = loginClienteNovo("cliente_func", "cliente-func@example.com");

        mvc.perform(get("/funcionarios").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/funcionarios/1").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/funcionarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/funcionarios/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void clienteNaoListaNemConsultaDevolucoesDeOutrosClientes() throws Exception {
        dadosDeOutroCliente();
        String clienteToken = loginClienteNovo("cliente_dev", "cliente-dev@example.com");

        mvc.perform(get("/devolucoes").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/devolucoes/status/EM_ANALISE").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/devolucoes/9800").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isNotFound());
        mvc.perform(get("/devolucoes/999999").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isNotFound());
        mvc.perform(get("/devolucoes/pedido/9800").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isNotFound());
        mvc.perform(get("/devolucoes/pedido/9800/todas").header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void funcionarioListaEConsultaDevolucoesDeQualquerCliente() throws Exception {
        dadosDeOutroCliente();

        mvc.perform(get("/devolucoes").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/devolucoes/status/EM_ANALISE").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/devolucoes/9800").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/devolucoes/pedido/9800").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/devolucoes/pedido/9800/todas").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}
