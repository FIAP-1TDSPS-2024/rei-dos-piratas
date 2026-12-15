# AGENTS.md — Rei dos Piratas

Guia para agentes de IA (Claude Code e similares) que trabalham neste repositório.
Leia inteiro antes de alterar código. Em caso de conflito com o `README.md`, **este arquivo e o código prevalecem** (o README ainda descreve a fase FIAP: Azure, Oracle e PagBank).

> **Trabalho em andamento:** refatoração de Clean Architecture. Leia `docs/refatoracao-clean-architecture.md` antes de começar e mantenha-o atualizado.

## Contexto do produto

E-commerce de mangás (foco em One Piece, novos e usados), migrando a loja "Rei dos Piratas" da Shopee para infraestrutura própria. Origem acadêmica (Challenge FIAP), agora evoluindo para produção real com **deploy na AWS** (abordagem ainda em definição).

- Idioma do domínio, código, commits e documentação: **português** (sem acentos em identificadores Java).
- Integrações externas: **S3** (imagens de produto por URL pré-assinada, porta `GatewayArquivo`), **ViaCEP** (endereço pelo CEP, porta `GatewayCep`), **Melhor Envio** (frete/etiquetas/logística reversa) e **Asaas** (cobrança PIX e cartão de crédito tokenizado, webhooks de pagamento e estorno) e **SMTP** (e-mails transacionais, porta `GatewayEmail`). PagBank não é mais usado.
- Front web server-side com **Thymeleaf** (painel de funcionários) + API REST consumida pelo app mobile (repo separado: `FIAP-1TDSPS-2024/rei-dos-piratas-mobile`).

## Stack

| Item | Versão / ferramenta |
|---|---|
| Java | 21 |
| Spring Boot | 3.3.x (Web, Data JPA, Security, Validation, HATEOAS, Thymeleaf) |
| Spring Cloud | 2023.0.x — OpenFeign (clientes HTTP externos) |
| Spring Cloud AWS | 3.2.x — SQS (fila de eventos de cobrança) |
| Banco | **PostgreSQL** (produção) / H2 em modo PostgreSQL (testes) |
| Migrations | Flyway, em `src/main/resources/db.migracao` |
| Auth | JWT (jjwt 0.12) + refresh token + sessões persistidas; cookies na web |
| Docs da API | springdoc-openapi (Swagger UI) |
| Logs | Logback + logstash-logback-encoder (JSON, Datadog) |
| Build | Maven Wrapper (`mvnw` / `mvnw.cmd`) |
| Cobertura | JaCoCo |

## Layout do repositório

```
/                       raiz do git (CI/CD e docs gerais)
├── AGENTS.md / CLAUDE.md
├── buildspec.yml       AWS CodeBuild -> imagem Docker -> ECR (alvo atual)
├── .github/workflows/  GitHub Actions -> Azure Web App (legado)
├── azure-pipelines.yaml (legado)
└── Java/rei-dos-piratas/   <- PROJETO MAVEN (rode os comandos daqui)
    ├── pom.xml, Dockerfile, compose.yaml, .env (não versionado)
    └── src/main/java/br/com/fiap/rei_dos_piratas/
        ├── domain/          entidades, enums, exceções, interfaces de repositório
        ├── application/     serviços (interfaces + impl) = casos de uso
        ├── interfaces/      controllers de aplicação, DTOs, GlobalExceptionHandler
        └── infrastructure/  Spring: REST, MVC, config de beans, JPA, Feign, segurança, mappers
```

## Arquitetura (Clean Architecture)

Regra de dependência: `infrastructure` → `interfaces` → `application` → `domain`. Camadas internas não conhecem as externas.

**Fluxo de uma requisição** (exemplo: Produto):
1. `infrastructure/api_rest/ProdutoRestController` — `@RestController`, anotações OpenAPI, só traduz HTTP.
2. `interfaces/controller/ProdutoController` (+ `impl/ProdutoControllerImpl`) — converte DTO ↔ entidade de domínio e chama o serviço.
3. `application/service/ProdutoService` (+ `impl/ProdutoServiceImpl`) — regras de negócio, validação (`jakarta.validation.Validator`), transações.
4. `domain/repository/ProdutoRepository` — interface (porta).
5. `infrastructure/repository/Impl/ProdutoRepositoryImpl` — adaptador que usa `JpaProdutoEntityRepository` (Spring Data) + `infrastructure/mapper/jpa/...` para converter `JpaProdutoEntity` ↔ `Produto`.

**Injeção de dependência:** classes de `domain`, `application` e `interfaces` **não** recebem `@Service`/`@Component`. Os beans são montados manualmente em `infrastructure/config/<contexto>/` (`XxxServiceConfig`, `XxxRepositoryConfig`, `XxxControllerConfig`) via `@Bean` e construtor. Ao criar uma nova feature, siga este padrão.

**Checklist para uma nova feature/entidade** (cada item é implementado pelo ciclo TDD descrito em [Desenvolvimento orientado a testes](#desenvolvimento-orientado-a-testes-tdd)):
- [ ] Entidade em `domain/entity`, enums em `domain/Enum`, exceções em `domain/exceptions`
- [ ] Interface de repositório em `domain/repository`
- [ ] `JpaXxxEntity` em `infrastructure/entity/<contexto>`, `JpaXxxEntityRepository`, `XxxRepositoryImpl`, mapper JPA
- [ ] Serviço (interface + impl) em `application/service`
- [ ] DTOs `XxxInDto`/`XxxOutDto` em `interfaces/dto/<contexto>`, controller (interface + impl), mapper DTO
- [ ] `XxxRestController` em `infrastructure/api_rest` com `@Tag`/`@Operation`/`@ApiResponses`
- [ ] Classes de config `@Configuration` em `infrastructure/config/<contexto>`
- [ ] Migration Flyway nova (se mexer no banco)
- [ ] Testes escritos **antes** do código de produção: unitários do serviço, RestController e, se for fluxo crítico, integração

**Dívida técnica conhecida (não piorar; corrigir quando tocar no arquivo):**
- Pagamento já usa a porta `domain/gateway/GatewayPagamento` (adaptador `infrastructure/external_interface/asaas/GatewayPagamentoAsaas`). Eventos de cobrança chegam ao `application` como `EventoPagamento` de domínio (traduzidos no `TradutorEventoAsaas`, chamado pelo listener). Frete usa a porta `domain/gateway/GatewayFrete` (adaptador `infrastructure/external_interface/melhorenvio/GatewayFreteMelhorEnvio`; o token OAuth fica no `ProvedorTokenMelhorEnvio`). O webhook de rastreio entra por `melhorenvio/WebhookRastreioMelhorEnvio` (HMAC + tradução) e chega ao `application` como `EventoRastreio`.
- Evento externo novo: o adaptador traduz o DTO do fornecedor para um evento de domínio e **descarta** (vazio + log `WARN`) o que não dá para processar, sem lançar exceção; o serviço só recebe o evento de domínio.
- Integração externa nova: porta em `domain/gateway` com tipos de domínio, adaptador + DTOs do fornecedor em `infrastructure/external_interface/<fornecedor>[/dto]`, teste de contrato do adaptador com **WireMock** (ex.: `GatewayPagamentoAsaasTest`) e serviço testado com mock da porta.
- `ArquiteturaTest` (ArchUnit) verifica as regras de camada de forma **estrita** (sem congelamento): `domain`/`application` não dependem de `infrastructure`/`interfaces`; `domain` não depende de `application` nem do Spring; `application` só usa o Spring para `org.springframework.transaction`; `interfaces` não depende de `infrastructure`; `domain`/`application` não usam Feign; `@Service`/`@Component`/`@Configuration` só em `infrastructure`. Se uma regra falhar, corrija o código; não afrouxe a regra nem volte a congelar violações. Exceção conhecida, fora das regras: Jackson em `domain/entity/Usuario`.
- Classe de configuração específica de um cliente Feign (`configuration = ...`) **não** leva `@Configuration`: com ela os beans (interceptor, `ErrorDecoder`) viram globais e vazam para os outros clientes (já aconteceu: o token do Melhor Envio ia para o Asaas).
- `domain/entity/Usuario` usa anotações do Jackson. O domínio deveria ser Java puro (Lombok e Bean Validation são tolerados).
- Usuário logado: use sempre `UsuarioAtualService` (`identidade()`, `identidadeSeAutenticado()`, `possuiPermissao()`); nunca `SecurityContextHolder`/`CustomUserDetails` fora de `infrastructure`.
- Mappers DTO ↔ domínio ficam em `interfaces/mapper`; mappers JPA e `PageMapper` em `infrastructure/mapper/jpa`.
- O pacote `domain/Enum` tem nome fora do padrão (maiúsculo); não renomeie sem pedido explícito, é uma mudança grande.
- Pedido de cartão que ficou sem resposta do Asaas e cuja cobrança de fato não foi criada fica `AGUARDANDO_PAGAMENTO` para sempre, com o estoque reservado (nenhum webhook chega). Falta uma rotina que expire esses pedidos.

## Domínio e validação

- **Regras e validações de entidade ficam no domínio**, nunca espalhadas em controllers ou serviços:
  - formato e obrigatoriedade de campos: Bean Validation (Jakarta) na própria entidade/record, com `message` em português (padrão de `Produto`, `Pedido`, `Pagamento`);
  - invariantes que não cabem em anotação: no construtor (record compacto) ou em método do domínio, lançando `RegraDeNegocioException` (ex.: `PagamentoCartao` exige cartão salvo **ou** novo; `RegraParcelamento.validar`);
  - associações validadas em cascata com `@Valid` (ex.: `Pedido.pagamento`, `PagamentoCartao.novoCartao`).
- O serviço chama o `jakarta.validation.Validator` antes de gravar (como `ProdutoServiceImpl`) e traduz violações em `ValidacaoException`. DTOs de entrada validam só o formato da requisição (`@NotNull`, `@Valid`); a regra de negócio não é duplicada neles.
- Regras configuráveis (limites, valores mínimos) viram objetos de domínio montados no `@Configuration` a partir de variáveis de ambiente (ex.: `RegraParcelamento`); nada de `@Value` em `domain`/`application`.
- **Agregados:** a entidade raiz contém as filhas e o repositório é só da raiz (ex.: `Pedido` contém `Pagamento`, um por pedido; não existe `PagamentoRepository`). A filha não referencia a raiz, para evitar ciclo no `toString`/`equals` do Lombok.
- Para mudar uma entidade filha, **altere o objeto existente** (`pedido.getPagamento().setStatus(...)`). Substituir por um `new` sem id faz o Hibernate inserir antes de apagar e viola a chave única.
- Valor obrigatório no banco precisa estar preenchido no domínio antes do primeiro `create` (ex.: `pagamento.valor` junto com `pedido.valorTotal`).
- **E-mail** (`domain/entity/Email`, tabela `EMAILS`, V54): destinatário `Usuario` (cliente **ou** funcionário: no banco, `cliente_id` e `funcionario_id` com `CHECK` de exatamente um, porque os ids das duas tabelas podem coincidir), `enderecoDestino` (o endereço usado no envio, copiado do usuário em `Email.novo`), `TipoEmailEnum`, assunto (até 150), texto, `anexo`, `pedidoId` opcional (outro agregado: só o id) e `dataEnvio` (vazia até `registrarEnvio`, que não aceita segundo envio). Tipo novo exige migration que troque o `ck_emails_tipo` (hoje V55) **e** um modelo em `templates/email/`. Repositório `EmailRepository` (`salvar` escolhe a FK pelo tipo do usuário; usuário sem id é recusado). Envio só pelo `EmailService.enviar(SolicitacaoEmail)`: o `RenderizadorEmail` monta o HTML (gravado em `texto`, histórico do que o cliente recebeu; a variável `nome` vem do destinatário), T1 grava → `GatewayEmail.enviar` fora de transação → T2 relê e `registrarEnvio` (fuso `America/Sao_Paulo`). Falha do provedor vira `EnvioEmailException` (502), o e-mail fica sem `dataEnvio` e a exceção sobe: quem chama decide se a falha do e-mail pode desfazer o próprio fluxo (em geral não pode). Adaptadores: `GatewayEmailSmtp` (`MimeMessageHelper`, HTML + anexos `AnexoEmail`, `MailException`/`MessagingException` viram `EnvioEmailException`) e `RenderizadorEmailThymeleaf` (motor Thymeleaf da aplicação, `templates/email/<tipo-com-hifen>.html`, `urlLoja` em todo modelo). Modelos: `email/layout.html` (fragmentos `email`, `botao`, `itens`, `reais`), CSS embutido nas tags e layout em tabelas (clientes de e-mail ignoram `<style>` externo); o contrato de variáveis de cada modelo fica no comentário `<!--/* */-->` do topo (não vai para o HTML). `PROMOCAO` exige `linkDescadastro` (o rodapé oferece o cancelamento); ainda não existe opt-in/opt-out de marketing no sistema. Nada de endereço, nome ou corpo do e-mail em log (só id, tipo e quantidade de anexos); `MensagemEmail`, `AnexoEmail` e `SolicitacaoEmail` escondem esses dados no `toString`. Fluxos que usam o `EmailService`: confirmação de e-mail do cadastro e **confirmação do pedido** (`CONFIRMACAO_PEDIDO`): só quando o evento de pagamento libera o pedido agora (`AGUARDANDO_PAGAMENTO` → `PREPARANDO_ENVIO`; evento repetido, `RECEBIDA` depois de `CONFIRMADA` ou pagamento de pedido cancelado não enviam). A `SolicitacaoEmail` é montada dentro da transação do evento (cliente e itens são LAZY) e enviada depois do commit, em `processarEventoCobranca`; falha só gera log `ERROR` `[EMAIL-PEDIDO]` com o id do pedido (pagamento e nota seguem; sem nova tentativa automática). Link do pedido: `APP_URL_LOJA/web/conta/pedidos/{id}`. **Nota fiscal ao cliente** (`NOTA_FISCAL`): só quando a nota de venda vira `AUTORIZADA` agora (consulta ou webhook; já autorizada, pedido cancelado, nota de devolução, rejeitada/erro/contingência não enviam; contingência que é autorizada depois envia). O `NotaFiscalServiceImpl` devolve no `ProximosPassos` a `SolicitacaoEmail` montada na transação; no `concluir`, **antes** do XML (a falha do XML sobe para nova tentativa, mas aí a nota já está autorizada e o e-mail não seria gerado de novo), baixa o DANFE (`GatewayNfe.baixarDanfe`) e anexa (`nota-fiscal-pedido-{id}.pdf`, `danfeAnexo=true`). DANFE indisponível: envia sem anexo (`danfeAnexo=false`, log `WARN`); falha no envio: log `ERROR` `[EMAIL-NFE]`, sem afetar a nota nem o evento. **Rastreio do pedido** (`ACOMPANHAMENTO_PEDIDO` ao ser postado, `ENTREGA_PEDIDO` ao ser entregue): `PedidoService.rastreioPedidoWebhook` (transacional) devolve `EfeitosRastreio` (`application/service`, `NENHUM` = nada a fazer) com a `SolicitacaoEmail` só quando o evento muda o pedido agora (postado vindo de `PREPARANDO_ENVIO`/`AGUARDANDO_GERACAO_ETIQUETA`/`AGUARDANDO_POSTAGEM`; entregue vindo de qualquer status que não `ENTREGUE`); o `RastreioServiceImpl` envia depois do commit e só loga a falha (`[EMAIL-RASTREIO]`, sem lançar, para o webhook não repetir). Entregue sem data no evento: o e-mail usa o dia em São Paulo. **Devolução** (`DEVOLUCAO` ao ser solicitada, `CONFIRMACAO_DEVOLUCAO` ao ser concluída): o `solicitarDevolucao` não é `@Transactional`; grava (e aprova, no arrependimento) num `emTransacao` que devolve a `SolicitacaoEmail` montada com a devolução recebida (pedido, cliente e itens) e envia depois do commit; solicitação recusada (devolução ativa) não envia. O `concluirDevolucao` envia no fim, depois do `estornar`, com `valorEstorno` = `valorAReembolsar()`; erro antes disso (status, estorno recusado pelo domínio) não envia. Falha só gera log `ERROR` `[EMAIL-DEVOLUCAO]` com o id da devolução. Link: o detalhe do pedido na área do cliente. O rastreio da devolução (postada/recebida) ainda não envia (não há modelo). **Cancelamento do pedido** (`CANCELAMENTO_PEDIDO`): enviado no fim do `cancelarPedido` (que não é transacional: tudo já está gravado ali), depois do estorno/cancelamento da nota ou do cancelamento da cobrança; `valorEstorno` só quando o pedido estava pago; falha só gera log `ERROR` `[EMAIL-PEDIDO]`. **Cancelamento automático** (mesmo `CANCELAMENTO_PEDIDO`, com `motivo`): boleto/PIX vencido (`PAYMENT_OVERDUE`) e cartão recusado por evento, só quando o evento cancela o pedido agora; vai no `EfeitosEvento.email` e sai depois do commit. O motivo é um texto fixo para o cliente (`MOTIVO_CANCELAMENTO_VENCIMENTO`/`_RECUSA`), nunca a mensagem do Asaas. Recusa e falha na cobrança dentro do `fazerPedido` não enviam: o cliente vê o erro no checkout.
- **Confirmação de e-mail do cadastro com senha** (V56/V57): `Cliente.emailConfirmadoEm` (vazio = pendente; `confirmarEmail` só grava se vazio e não reativa conta excluída; o `update` do repositório nunca apaga a data). `ConfirmacaoEmailService.cadastrar` cria o cliente pendente (`ClienteService.create`, transação própria) e, depois do commit, emite um `TokenUsuario` (`FinalidadeToken.CONFIRMACAO_EMAIL`, 24 h, uso único, 32 bytes aleatórios; o banco, tabela `TOKENS_USUARIO`, guarda só o SHA-256 em hex) e envia `CONFIRMACAO_EMAIL` com o link `APP_URL_LOJA/web/cadastro/confirmar?token=...`, fora de transação. Falha no envio só gera log `ERROR` (o cadastro fica; o cliente pede outro link). Novo link invalida os anteriores (`usado_em`). Login com senha: a senha é conferida **antes**; pendente recebe `EmailNaoConfirmadoException` (403) e nenhuma sessão. `/auth/cadastro` e `/web/auth/cadastro` respondem 201 **sem** tokens/cookies. Reenvio (`ConfirmacaoEmailService.reenviar`): mesma resposta exista ou não a conta; ignora conta excluída, já confirmada ou pedido a menos de 1 minuto do último link. Cadastro pelo Google nasce confirmado e o vínculo confirmado com a senha (`confirmarVinculo`) também confirma o e-mail. Funcionário não confirma e-mail. Nada de e-mail, token ou hash em log (só `clienteId`).
- **Esqueci minha senha** (só cliente; V58): `RedefinicaoSenhaService` com `TokenUsuario` de finalidade `REDEFINICAO_SENHA` (60 min, uso único, só o hash no banco). `solicitar`: mesma resposta exista ou não a conta; ignora conta excluída e pedido a menos de 1 minuto do último link; novo link invalida os anteriores; envia `RECUPERACAO_SENHA` (`APP_URL_LOJA/web/senha/redefinir?token=...`) fora de transação, falha só gera log `ERROR`. `redefinir`: a senha é validada **antes** (regra do `Usuario`, 8 a 20; senha inválida não gasta o link), depois, numa transação, o token é usado (bloqueio da linha), o hash da senha é gravado, o e-mail pendente é confirmado (abrir o link prova a posse) e `SessaoRepository.revogarTodas` encerra todas as sessões do cliente (update em lote; chame por último, ele limpa o contexto de persistência). Conta excluída recusa o link. Cliente só com Google pode criar senha por esse caminho. API: `POST /auth/senha/recuperar` (202) e `POST /auth/senha/redefinir` (204; link inválido 400). Web: `/web/senha/esqueci` e `/web/senha/redefinir` (públicas; POSTs com CSRF; a página do link responde `Referrer-Policy: same-origin` e `Cache-Control: no-store`, o token só vai no campo oculto; **não** use `no-referrer`, que manda `Origin: null` no POST do formulário). Login web com `?senhaRedefinida`. Nada de e-mail, token, hash ou senha em log. Pendência: cadastro pendente que nunca é confirmado segura o e-mail (ninguém mais cadastra com ele) e ainda não expira.
- Repositórios lançam `NoSuchElementException` quando o id não existe; o serviço traduz para `ResourceNotFoundException` (404). Nunca deixe a `NoSuchElementException` chegar ao controller (vira 500).
- Erro de negócio nunca é `IllegalArgumentException`/`IllegalStateException` genérica: use as exceções de `domain/exceptions`, senão a resposta vira 500.

## Comandos

Execute a partir de `Java/rei-dos-piratas`. No Windows (PowerShell) use `.\mvnw.cmd` no lugar de `./mvnw`.

Ambiente local: o `JAVA_HOME` padrão da máquina pode não ser o 21 (ex.: sdkman em Java 7) — aponte para um JDK 21 antes do `mvnw`. Se o mirror Maven corporativo do `~/.m2/settings.xml` estiver inacessível, rode com `-s <settings sem mirror>`.

```bash
./mvnw clean verify                      # build completo + testes + relatório JaCoCo (target/site/jacoco)
./mvnw test                              # todos os testes (H2, sem dependências externas)
./mvnw test -Dtest=ProdutoServiceImplTest          # uma classe
./mvnw test -Dtest=ProdutoServiceImplTest#metodo   # um método
./mvnw spring-boot:run                   # sobe a app (precisa das variáveis de ambiente)
node --test src/test/js/                            # testes JS (web-auth.js, checkout.js)
docker compose up -d postgres            # Postgres local na porta 5432
```

Teste de migrations contra Postgres real (base **vazia e exclusiva** de teste, nunca produção):
```bash
./mvnw test -Dtest=DatabaseMigrationIntegrationTest -Dspring.profiles.active=postgresql-test
# requer TEST_DB_URL, TEST_DB_USER, TEST_DB_PASSWORD
```

**Antes de considerar uma tarefa concluída:** `./mvnw test` precisa passar. Se algum teste já falhava antes da sua mudança, informe em vez de "consertar" o teste para passar.

## Configuração e variáveis de ambiente

Tudo vem de variáveis de ambiente referenciadas em `application.properties` (localmente via `.env`, que **não** é versionado):

- Banco: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`
- JWT: `JWT_SECRET` (obrigatória, sem padrão), `JWT_EXPIRATION`. A chave HMAC do cookie do pedido de autorização OAuth2 é derivada dela
- Login com Google (OIDC): `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` (padrão `nao-configurado`: a app sobe, mas o login com Google falha), `GOOGLE_REDIRECT_URI` (padrão `{baseUrl}/login/oauth2/code/google`; em produção, a URL pública HTTPS cadastrada no Google Cloud Console)
- Logs de SQL: `JPA_SHOW_SQL` (padrão `false`)
- S3 (imagens de produto): `S3_BUCKET_NAME_PRODUTOS` (sem padrão; o teste usa `bucket-teste`). Credenciais pela cadeia padrão da AWS
- S3 (XML das notas fiscais): `S3_BUCKET_NAME_NOTAS_FISCAIS` (sem padrão; o teste usa `bucket-notas-teste`). Bucket privado, separado das imagens; recomendado versionamento + Object Lock (guarda legal do XML)
- ViaCEP: `CEP_URL` (padrão `https://viacep.com.br`)
- Melhor Envio: `ME_URL`, `ME_CLIENT_ID`, `ME_SECRET`, `ME_REDIRECT_URI`, `ME_SERVICE_DEVOLUCAO` (serviço usado no frete reverso)
- Asaas: `COBRANCA_URL` + token de acesso
- E-mail (SMTP): `EMAIL_HOST` (padrão `smtp.gmail.com`), `EMAIL_PORT` (padrão `587`, STARTTLS obrigatório), `EMAIL_USERNAME` e `EMAIL_PASSWORD` (sem padrão: a app sobe, mas o envio falha; no Gmail use senha de app), `EMAIL_REMETENTE` (padrão: o `EMAIL_USERNAME`), `EMAIL_NOME_REMETENTE` (padrão `Rei dos Piratas`), `APP_URL_LOJA` (link da loja nos modelos; padrão `http://localhost:8080`). Prazos SMTP de 10 s (conexão, leitura e escrita)
- SysVelox (NF-e): `SYSVELOX_URL` (padrão `https://api.sysvelox.com`), `SYSVELOX_API_KEY` (`sk_test_`/`sk_live_`), `SYSVELOX_COMPANY_ID`. Client `NfeAppClient` com config própria `NfeFeignConfig` (sem `@Configuration`) e `SysveloxErrorDecoder`
- Indicadores da NF-e de venda (`RegraNotaFiscal`, pendentes de decisão do contador): `NFE_MODALIDADE_FRETE` (0, 1, 2, 3, 4 ou 9; padrão provisório `0`, frete contratado pela loja) e `NFE_INDICADOR_PRESENCA` (0 a 9; padrão provisório `2`, venda pela internet). Valores do projeto até a decisão do contador (D-05 e D-06 em `tributacao-brasileira/decisoes-do-contador.md`)
- Parcelamento no cartão: `PAGAMENTO_PARCELAMENTO_VALOR_MINIMO` (padrão `100.00`), `PAGAMENTO_PARCELAMENTO_MAX_PARCELAS` (padrão `3`)
- Boleto: `PAGAMENTO_BOLETO_DIAS_VENCIMENTO` (padrão `3`, dias corridos)
- AWS SQS: `SQS_ENABLED` (listeners só existem se `true`), `SQS_QUEUE_NAME_COBRANCA` (eventos do Asaas), `SQS_QUEUE_NAME_NFE` (eventos de NF-e da SysVelox), `AWS_REGION` (padrão `sa-east-1`), credenciais pela cadeia padrão da AWS (IAM role em produção)
- Web: `AUTH_COOKIE_SECURE` (`false` só em HTTP local), `APP_ALLOWED_ORIGINS`, `APP_SIMULADOR_EVENTOS` (padrão `false`; liga o simulador de eventos do Asaas/Melhor Envio no painel — **nunca** em produção)
- Datadog RUM: `DD_RUM_*`

Ao adicionar configuração nova: use `${VARIAVEL:padrao-seguro}` no properties, documente aqui e no README, e nunca coloque valores reais.

## Banco de dados e migrations

- `spring.jpa.hibernate.ddl-auto=validate`: o schema é **somente** Flyway. Toda mudança em entidade JPA precisa de migration correspondente.
- Nome: `V<próximo número>__descricao_em_snake_case.SQL` (a última é `V58`; confira antes de criar).
- **Nunca edite uma migration já existente** — crie uma nova. Migrations aplicadas são imutáveis.
- SQL deve rodar em PostgreSQL **e** em H2 modo PostgreSQL (os testes usam os mesmos scripts).
- Enums são persistidos como texto (ver `V33__normaliza_enums_textuais`).
- Migration de dados (backfill) fica separada da de estrutura e é **idempotente** (`... WHERE NOT EXISTS (...)`), como a `V39`.
- Remover coluna ou tabela é irreversível: só depois de copiar os dados e de o código parar de usá-la, em migration própria (ex.: `V38` cria → `V39` copia → `V40` apaga).
- Nomeie constraints (`fk_`, `uk_`, `ck_`) e use `CHECK` para enums textuais, como na `V37`/`V38`.

## Convenções de código

- Nomes em português: `ProdutoServiceImpl`, `findById`, `listAll` (verbos CRUD em inglês são aceitos, como já existe).
- DTOs de entrada/saída: `XxxInDto` / `XxxOutDto`. JSON em `snake_case` (configuração global do Jackson).
- Injeção por construtor; Lombok liberado (`@Data`, `@Slf4j` etc.).
- Logs com prefixo de contexto: `log.info("[REPO-PRODUTO] ...")`. Nunca logar senha, token, CPF completo ou dados de cartão (ver [Dados de cartão](#dados-de-cartão-e-dados-sensíveis)). Logue ids e quantidades, não objetos inteiros.
- Erros de negócio lançam exceções de `domain/exceptions` (`RegraDeNegocioException`, `ResourceNotFoundException`, `ValidacaoException`...); a resposta HTTP é montada no `GlobalExceptionHandler`. Não retorne `ResponseEntity` de erro manualmente nos controllers.
- Mensagens para o usuário em `messages.properties` (pt-BR) e `messages_en.properties`.
- Paginação usa `domain/entity/Page`, não o `Page` do Spring, fora da infraestrutura.

### Transações

- `@Transactional` só vale quando o método é chamado **de fora** do bean (pelo proxy do Spring). Chamar `this.outroMetodoTransacional()` não abre transação: o método público de entrada precisa ter a anotação (ex.: `fazerPedido(Pedido, PagamentoCartao)`). Sintoma típico: `LazyInitializationException` ou "no Session".
- **Chamada externa que move dinheiro não fica dentro de transação de banco.** Padrão (ver `PedidoServiceImpl.fazerPedido(Pedido, PagamentoCartao)`): T1 grava e confirma → chamada ao fornecedor sem transação → T2 **relê** o agregado (o webhook pode ter chegado antes) e registra o resultado sem rebaixar status. As transações explícitas usam a porta `domain/gateway/ExecutorTransacional`. Sem resposta do fornecedor (`CobrancaSemRespostaException`) não se repete a chamada.
- Quando um erro de negócio precisa **gravar estado antes de subir** dentro de uma única transação (ex.: `AutenticacaoServiceImpl` registra a tentativa e lança `CredenciaisInvalidasException`), use `@Transactional(noRollbackFor = ...)` para essa exceção. No fluxo com transações explícitas (cartão), grave o estado num `emTransacao` próprio e lance a exceção depois.
- Mappers JPA acessam relacionamentos `LAZY`: chame-os dentro da transação do repositório (as implementações já são `@Transactional(readOnly = true)` na classe).

### Datas e fuso horário

- Datas de negócio (entrega, conclusão de devolução etc.) são no fuso da loja, `America/Sao_Paulo`.
- `OffsetDateTime` vindo de API externa chega em UTC (o Jackson ajusta). Converta antes de extrair a data: `deliveredAt().atZoneSameInstant(ZoneId.of("America/Sao_Paulo")).toLocalDate()`. Nunca `toLocalDate()` direto: depois das 21h de Brasília a data vira o dia seguinte.
- Testes não dependem do fuso da JVM: use datas fixas ou `LocalDate.now(ZoneId.of("America/Sao_Paulo"))`.

### Pagamentos (Asaas)

- O pagamento faz parte do `Pedido` (1–1). Status do `Pagamento`: `PENDENTE` → `CONFIRMADO` → `RECEBIDO`, ou `RECUSADO`/`CANCELADO`/`ESTORNADO`.
- Cartão: o Asaas autoriza na própria criação da cobrança. Aprovado (`CONFIRMED`) → `CONFIRMADO`; recusado → HTTP 400, traduzido pelo `AsaasErrorDecoder` em `PagamentoRecusadoException` (422); em análise de risco → continua `PENDENTE` até o webhook.
- Cobrança à vista envia `value`; parcelada envia `installmentCount` + `totalValue`. O limite de parcelas vem da `RegraParcelamento`.
- `remoteIp` (IP do **comprador**, nunca o do servidor) é obrigatório na tokenização e na cobrança com cartão. O `PedidoRestController` lê o primeiro IP do `X-Forwarded-For` (atrás do load balancer) ou, sem o header, o endereço da conexão, e o repassa até o `PagamentoCartao`.
- A recusa é identificada pelo **código** do erro (`invalid_creditCard`), não pela descrição, e só nas chamadas de cartão (`criarNovaCobranca`/`tokenizarCartao`). Outros 400 (campo inválido) são `ApiExternaException`. O log do `AsaasErrorDecoder` traz código e descrição.
- O cliente Feign do Asaas usa `read-timeout` de 60s (recomendação do Asaas para cartão; timeout curto arrisca cobrança duplicada em nova tentativa).
- Sandbox: cartão `4444 4444 4444 4444` aprova; `5184019740373151` e `4916561358240741` são recusados de propósito.
- Boleto: vence em `RegraBoleto.diasVencimento` (configurável) e é enviado com `daysAfterDueDateToRegistrationCancellation=1`, para deixar de ser pagável logo após o vencimento (sem isso o Asaas aceita pagamento por até 99 dias). Guardamos `urlBoleto` e `dataVencimento` no `Pagamento`; linha digitável e código de barras são consultados na hora (`GET /pedidos/{id}/boleto`). No sandbox, `POST /v3/sandbox/payment/{id}/confirm` simula o pagamento.
- `PAYMENT_OVERDUE` (boleto/PIX) com pedido `AGUARDANDO_PAGAMENTO`: cancela o pedido, devolve o estoque e marca o pagamento `CANCELADO`. Pagamento que chega com o pedido já `CANCELADO` **não reativa** o pedido: o pagamento vira `RECEBIDO`/`CONFIRMADO` e é **estornado automaticamente** (uma vez só; pagamento `ESTORNADO` não volta a `RECEBIDO`).
- **Estornos** (`Estorno`, filha de `Pagamento`, 1–N; tabela `ESTORNOS`): sempre pelo `EstornoPagamentoService` — T1 registra o estorno `SOLICITADO` junto com o motivo (cancelamento, devolução), a chamada ao Asaas roda fora de transação e a T2 relê o pedido e grava o resultado sem desfazer o que um evento já concluiu. Regras no domínio: só pagamento confirmado/recebido, total não passa do valor pago, uma devolução estorna uma vez, conclusão do valor todo marca o pagamento `ESTORNADO`.
  - PIX e cartão: `POST /v3/payments/{id}/refund` (parcial com `value`). Boleto: `POST /v3/payments/{id}/bankSlip/refund` devolve um link onde o cliente informa os dados bancários (estorno `AGUARDANDO_CLIENTE`, exposto em `GET /pedidos/{id}/estornos`).
  - Recusa do Asaas (ex.: saldo insuficiente no PIX, as taxas não voltam) marca `FALHOU` sem desfazer o cancelamento/devolução: ação manual. Sem resposta: fica `SOLICITADO`, sem nova tentativa; o evento resolve.
  - Eventos `PAYMENT_REFUNDED`/`PARTIALLY_REFUNDED`/`REFUND_IN_PROGRESS`/`REFUND_DENIED` atualizam o estorno em aberto mais antigo; chargeback só gera log `ERROR`.
  - Cancelamento de pedido pago estorna o valor total (frete incluído); cobrança pendente é cancelada no Asaas (`DELETE`) depois do commit. Devolução: estorno ao concluir (funcionário, status `RETORNADO`), pelo valor dos itens; arrependimento do pedido inteiro inclui o frete de ida; o frete de volta nunca é cobrado do cliente.
- `PAYMENT_CONFIRMED` libera o envio (pedido `PREPARANDO_ENVIO` + nota de venda solicitada; **não** cria envio no Melhor Envio). O envio só entra no carrinho do Melhor Envio no `organizarPedidosParaEnvio` (ação do funcionário), com a chave da NF-e de venda autorizada em `options.invoice.key` (envio comercial; o item do carrinho não pode ser alterado depois, ver skill `melhor-envio`). O "organizar" recusa (`RegraDeNegocioException`, sem criar nem comprar nada) se algum pedido não tiver nota autorizada; `criarEnvio` e a compra rodam fora de transação e cada envio criado é gravado numa transação que relê o pedido. No cartão, `PAYMENT_RECEIVED` só chega quando o valor é creditado (~30 dias), com o pedido possivelmente já entregue.
- **Eventos externos são idempotentes e tolerantes a ordem:** evento repetido ou fora de ordem não lança exceção (a exceção faz o evento ser reprocessado sem fim) e nunca repete efeitos como devolver estoque.
- Erros HTTP do fornecedor são traduzidos no `ErrorDecoder` do Feign em exceções de `domain/exceptions`; `FeignException` crua não chega ao serviço.

## Testes

- JUnit 5 + Mockito + Spring Boot Test + `spring-security-test`.
- Espelhe o pacote da classe testada em `src/test/java/...`; nome `XxxTest`.
- Unitário de serviço: mock dos repositórios (interfaces de domínio).
- `infrastructure/api_rest`: testes com MockMvc.
- `integration/`: sobem contexto completo com H2 + Flyway; use para fluxos de pedido, autenticação e permissões.
- Integrações externas (Asaas, Melhor Envio, SQS) **sempre mockadas** nos testes. Nunca chame APIs reais.
- Mocks de fornecedor devem respeitar as restrições do banco: ids externos únicos (ex.: `id_cobranca`) são gerados por chamada, não fixos.
- Validações do domínio são testadas com o `Validator` em classes `XxxValidacaoTest` (um comportamento por teste: objeto válido sem violações; cada regra quebrada gera violação).
- Dados sensíveis têm teste de que **não aparecem** no `toString`, em mensagens de validação e no JSON de resposta.
- Sem dependência do relógio ou do fuso da máquina: datas fixas nos cenários de borda (ex.: entrega às 23h30 de Brasília).

## Desenvolvimento orientado a testes (TDD)

**Todo código de produção novo é escrito com TDD.** Isso vale para features, regras de negócio e correções de bug.

### O ciclo

1. **Red** — escreva um teste que descreve *um* comportamento esperado. Rode e **confirme que falha pelo motivo certo** (asserção falhando, não erro de compilação ou de configuração). Mostre a falha.
2. **Green** — escreva o mínimo de código de produção para esse teste passar. Nada além do que o teste exige.
3. **Refactor** — melhore nomes, remova duplicação e ajuste o design com todos os testes verdes. Rode a suíte de novo.
4. Repita com o próximo comportamento.

Para compilar no passo Red, é permitido criar a assinatura vazia (interface, método lançando `UnsupportedOperationException`, DTO sem lógica).

### Por onde começar (de dentro para fora)

1. **Domínio** (`domain/entity`) — regras puras, sem mocks. É onde ficam os testes mais rápidos e mais valiosos.
2. **Serviço** (`application/service/impl`) — mockando as interfaces de `domain/repository` e os clientes externos.
3. **Controller e REST** (`interfaces/controller/impl`, `infrastructure/api_rest`) — mapeamento, status HTTP e permissões com MockMvc.
4. **Repositório e integração** (`integration/`) — persistência real em H2 + Flyway para fluxos críticos (pedido, pagamento, devolução, autenticação).

### Correção de bugs

Antes de corrigir, escreva um teste que **reproduz o bug e falha**. Só então corrija. O teste fica no repositório como proteção contra regressão.

### Regras para o agente

- Não escreva código de produção sem um teste falhando que o justifique. Se a tarefa não tem como ser testada (ex.: ajuste de `Dockerfile`, CSS de template), diga isso explicitamente.
- Ao reportar uma tarefa, mostre a sequência: teste criado → falha observada → implementação → testes passando.
- Para tarefas maiores, liste antes os casos de teste planejados (caminho feliz, validações, erros, limites) e espere aprovação.
- Nunca altere ou apague um teste existente só para fazê-lo passar. Se o teste estiver errado, explique por quê e peça confirmação.
- Testes descrevem comportamento, não implementação: verifique resultados e efeitos observáveis, evite `verify` excessivo de chamadas internas.
- Nomeie os testes pelo comportamento, em português: `deveLancarEstoqueInsuficienteQuandoQuantidadeMaiorQueEstoque()`. Use `@DisplayName` quando ajudar na leitura.
- Estruture cada teste em **Arrange / Act / Assert** (dado / quando / então), um comportamento por teste.
- Código legado sem teste: ao modificá-lo, primeiro cubra o comportamento atual com testes de caracterização e depois faça a mudança.

## Segurança — limites para o agente

- **Nunca** leia, imprima, edite ou faça commit de `.env`, `.env.production` ou de qualquer credencial. Se precisar saber se uma variável existe, pergunte.
- Webhooks devem validar a origem (o rastreio do Melhor Envio usa assinatura HMAC via `HmacUtil`, comparada em tempo constante com `MessageDigest.isEqual`, nunca `equals`; assinatura ausente ou inválida responde 401 via `AssinaturaInvalidaException`), não logar o corpo recebido, deixar falha de processamento subir (não engolir com `catch (Exception)`) e ser idempotentes (eventos de cobrança Asaas passam por `EventoExterno` com lease). Não remova essas proteções; novos webhooks devem seguir o mesmo padrão.
- Mudanças em `infrastructure/security/*`, `SecurityConfig` ou regras de permissão (roles/perfis) exigem aprovação explícita e testes em `PermissoesIntegrationTest`.
- Não altere valores monetários com `double`/`float`; use `BigDecimal`.

### Dados de cartão e dados sensíveis

- **Número e CVV do cartão nunca são persistidos**: servem só para tokenizar no Asaas (`DadosCartaoCredito`, que não tem entidade JPA). Persistimos apenas o token, os 4 últimos dígitos e a bandeira (`CartaoCliente`).
- **Nenhuma informação de cartão em log**: nem número, CVV, token, últimos dígitos ou bandeira. Logue só ids e quantidades (ex.: "2 cartões ativos do cliente ID=5").
- Classes com dado sensível não podem expor esses dados no `toString` (o `@Data` e o `record` imprimem tudo): use `@ToString.Exclude` ou sobrescreva o `toString` do record. Vale para domínio e DTOs.
- Mensagens de validação de dado sensível não incluem o valor informado (sem `${validatedValue}`).
- O token do Asaas não sai da API: DTOs de saída expõem só id, bandeira e últimos dígitos; o app usa o id (`cartao_id`).
- Feign com `logger-level=basic` (nunca `full`, que loga o corpo com o cartão). Não logar corpo de requisição/resposta HTTP.
- Dados pessoais do cliente (cartões, endereços, pedidos) são sempre do **usuário logado**, via `UsuarioAtualService`; o endpoint não recebe id de cliente de fora. Confira também o `TipoConta`: ids de cliente e funcionário vêm de tabelas diferentes e podem coincidir.
- Endpoints exclusivos de cliente usam uma role só do perfil CLIENT no `SecurityConfig` (hoje `ENDERECO_MANAGE`, em `/carrinho`, `/enderecos`, `/cartoes`), além da checagem no serviço.

## Deploy e DevOps

- Imagem: `Java/rei-dos-piratas/Dockerfile` (multi-stage, JRE 21, usuário não-root, porta 8080). O build do Docker **pula os testes** — eles precisam rodar no CI antes.
- AWS (alvo): `buildspec.yml` (CodeBuild) gera a imagem, publica no ECR e emite `imagedefinitions.json` (formato ECS). Fila SQS para eventos de cobrança. Serviço de execução ainda não definido (ECS Fargate / App Runner / Elastic Beanstalk em avaliação).
- Azure (legado): `.github/workflows/main_rei-dos-piratas-app.yml` e `azure-pipelines.yaml`. Não remova sem pedido explícito.
- Health check: `HealthRestController`.
- Infraestrutura como código ainda não existe; ao propor, prefira Terraform ou AWS CDK em uma pasta `infra/` na raiz.

## Front-end web (Thymeleaf)

- Controllers MVC em `infrastructure/mvc` (só delegam aos controllers de `interfaces`), templates em `src/main/resources/templates` (área do cliente em `conta/`). Rotas: `/web/login` e `/web/cadastro` públicas (cadastro de cliente via `webAuth.cadastrar`, que leva a `/web/cadastro/confirmacao?enviado`); confirmação de e-mail pública: `GET /web/cadastro/confirmar?token=` (confirma e redireciona na hora, sem renderizar o token: `/web/login?confirmado` ou `/web/cadastro/confirmacao?link=invalido`), `GET /web/cadastro/confirmacao` e `POST /web/cadastro/confirmacao/reenviar` (CSRF pelo `th:action`, a página não carrega o `web-auth.js`); na API, `POST /auth/confirmacao-email/reenviar` (202); "esqueci minha senha" público: `GET`/`POST /web/senha/esqueci` e `GET`/`POST /web/senha/redefinir` (ver Domínio); `/web/conta/**` só cliente (`ENDERECO_MANAGE`); `/web/pedidos/**` e `/web/devolucoes/**` funcionário (`PEDIDO_WRITE`); `/web/simulador/**` só com `APP_SIMULADOR_EVENTOS=true`.
- Testes com `@WebMvcTest` renderizando o template real; permissões no `PermissoesIntegrationTest`. Comportamento de página em JS fica em `static/assets/*.js` com teste `node --test` em `src/test/js/` (ex.: `checkout.js`).
- Endereço: rua, bairro, cidade e estado vêm do CEP (`EnderecoService` consulta o `GatewayCep` ao salvar e sobrescreve o que veio do formulário; no CEP geral valem rua e bairro do cliente). O código IBGE do município (exigido na NF-e) vem do ViaCEP e fica em `Cidade.codigoIbge`; cidade gravada antes dele recebe o código no próximo endereço salvo nela. No checkout esses campos são somente leitura e preenchidos por `GET /web/conta/cep/{cep}`.
- Imagem de produto: o produto guarda só a **chave** do S3 (`ImagemProduto`: `produtos/<uuid>/imagem.<png|jpg|webp>`), nunca a URL. URL de upload (PUT, 5 min, presa ao `Content-Type`) e de visualização (2 h) são geradas pelo `ProdutoService`. Ao criar ou trocar a imagem, o serviço confere que o objeto existe (`GatewayArquivo.existe`). A leitura devolve `url_imagem` assinada. URL completa antiga é legado e é exibida como está. Erros do S3 viram `ArmazenamentoArquivoException` (502); na leitura, só deixam `url_imagem` nula. No formulário web o envio é do `assets/produto-imagem.js` (`POST /web/produtos/imagem/upload-url`, `PRODUTO_WRITE`).
- Informações fiscais: cada produto aponta para um perfil `InformacaoFiscal` (N:1, obrigatório) com NCM, origem, CFOP no mesmo estado e para outros estados, CSOSN, unidade, CST de PIS e de COFINS e CEST opcional (`domain/entity/fiscal`). As tabelas de códigos usam o número oficial como id e o domínio formata com zeros à esquerda (`codigo()`). Regras no domínio (Bean Validation): CFOP estadual começa com 5, interestadual com 6, CSOSN 300 só com NCM 4901/4902/4903. CRUD em `/informacoes-fiscais` e `/web/informacoes-fiscais` (`PRODUTO_WRITE`); perfil em uso não é excluído. No Simples Nacional não se calcula imposto por nota: o perfil só classifica.
- Nota fiscal (`domain/entity/fiscal/NotaFiscal`, tabela `NOTAS_FISCAIS`): a nota de venda é filha do `Pedido` (1–1, `pedido_id`) e a de devolução é filha da `Devolucao` (1–1, `devolucao_id`), com `devolucao = true` e `notaOriginal` apontando para a nota de venda (CHECK `ck_notas_fiscais_origem`). Criação só pelas fábricas `NotaFiscal.venda(pedidoId)` (chave `nfe-pedido-{id}`) e `NotaFiscal.devolucao(original, devolucaoId)` (chave `nfe-devolucao-{id}`; exige original de venda e autorizada). Status `SOLICITADA` → `PROCESSANDO` → `AUTORIZADA`/`CONTINGENCIA`/`REJEITADA`/`ERRO` → `CANCELADA`. O XML fica no S3 (só a chave em `chaveXml`). O `nota_fiscal` do JSON do pedido é a chave de acesso, só depois da autorização. Porta `domain/gateway/GatewayNfe` (adaptador `infrastructure/external_interface/feign/sysvelox/GatewayNfeSysVelox`) recebe `SolicitacaoNotaFiscal` e devolve records de domínio (`NotaFiscalAceita`, `SituacaoNotaFiscal`, `NotaFiscalCancelada`); **não** cria nem altera `NotaFiscal`: o serviço aplica o resultado à nota relida do banco. O adaptador só traduz (centavos sem arredondar, devolução com finalidade 4 + documento referenciado + `sem_pagamento`, DANFE em A4, timeout vira `NotaFiscalSemRespostaException`); códigos e indicadores vêm prontos na solicitação, montada por `SolicitacaoNotaFiscal.venda(pedido, nota, ufLoja, regra)` (CFOP estadual se a entrega é na UF da loja, interestadual nos outros casos; produto sem perfil fiscal impede a emissão). Emissão da venda: o `pagarPedido` (privado; o pedido só é liberado para envio pelo evento de pagamento) grava a nota `SOLICITADA` na transação do evento de pagamento; depois do commit, `processarEventoCobranca` (confirmado ou recebido) chama o `EmissaoNotaFiscalService` (T1 monta → `GatewayNfe.emitir` fora de transação → T2 relê e `registrarAceite`, sem rebaixar status nem trocar o `idDocumento`). Falha do emissor não desfaz o pagamento: a nota fica aguardando emissão (`aguardaEmissao()`) e é reenviada com a mesma chave no próximo evento de pagamento. `NotaFiscalService` (consulta, guarda do XML, cancelamento, DANFE), todos com chamada externa fora de transação e gravação que relê a nota: `atualizarSituacao(pedidoId)` aplica `NotaFiscal.aplicarSituacao` (status só avança: autorizada/rejeitada/cancelada não voltam, autorizada e rejeitada não trocam entre si, erro é transitório; motivo de rejeição cortado em 500) e, autorizada, baixa o XML e grava no bucket de notas (`notas-fiscais/<ano>/<chave>.xml`, só a chave em `chaveXml`; falha no S3 deixa para a próxima consulta). `cancelarNotaDeVenda` exige nota autorizada; recusa do emissor não muda a nota. `baixarDanfe` busca o PDF na API (não é guardado), só autorizada ou em contingência. O armazenamento das notas é um `GatewayUploadArquivo` próprio montado no `NotaFiscalServiceConfig` (não é bean, para o `GatewayArquivo` continuar único). O `SolicitacaoEnvio.para` exige a nota de venda autorizada e leva a chave de acesso ao envio. **Cancelamento do pedido** (só antes do envio, mercadoria sem circular): pedido pago com nota autorizada tem a nota cancelada no emissor depois do commit (`NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO`); falha (recusa, prazo de 24 h da SEFAZ, sem resposta) gera log `ERROR` e não desfaz o cancelamento nem o estorno; esses pedidos (cancelados com nota autorizada, `PedidoRepository.findCanceladosComNotaAutorizada`) aparecem em destaque no painel `/web/pedidos`, e o detalhe oferece "Tentar cancelar a nota de novo" (`POST /web/pedidos/{id}/nota-fiscal/cancelar`, `NotaFiscalService.cancelarNotaDePedidoCancelado`, só pedido cancelado). Nota `SOLICITADA` de pedido cancelado não é emitida; nota que é autorizada depois do cancelamento é cancelada pela própria consulta (`atualizarSituacao`). Painel: o detalhe do pedido (`/web/pedidos/{id}`) mostra a situação da nota e o botão "Consultar situação" (`POST /web/pedidos/{id}/nota-fiscal/consultar`, `PEDIDO_WRITE`). **Webhook da SysVelox:** uma Lambda (fora deste repositório) valida o HMAC e publica o corpo bruto na fila `SQS_QUEUE_NAME_NFE`; o `EventoNfeListener` lê o `EventoNfeDto`, o `TradutorEventoSysvelox` descarta (vazio + `WARN`) evento nulo, desconhecido (`nfce.*`) ou sem `document_id`, e o `RastreioNfeService` faz a idempotência pelo `EventoExterno` (origem `SYSVELOX`, chave `EventoNfe.chaveIdempotencia()` = documento + evento, porque o webhook não tem id do evento) e chama o `NotaFiscalService.processarEvento`, que acha a nota pelo `idDocumento` no pedido ou na devolução (`findByIdDocumentoNotaFiscal`) e aplica `EventoNfe.situacao()` com a mesma regra da consulta (status só avança, XML guardado, nota de pedido cancelado é cancelada; cancelamento informado pelo emissor preenche `dataCancelamento`). Documento que não é nosso: evento concluído sem erro. Falha: evento marcado `FALHA` e a exceção sobe para a fila reentregar. DANFE: `GET /pedidos/{id}/nota-fiscal/danfe` (API) e `GET /web/conta/pedidos/{id}/nota-fiscal/danfe` (área do cliente, link só com nota autorizada ou em contingência), PDF como anexo com `Cache-Control: no-store` (`DanfeResposta`); o `findById` confere o dono do pedido antes de buscar o PDF. Ainda não implementados: agendador de consulta (plano B do webhook), reemissão de nota rejeitada, emissão da nota de devolução e cancelamento fora do prazo.
- Produto não é apagado: "excluir" (`DELETE /produtos/{id}`, botão "Desativar" no painel) chama `Produto.desativar()`, porque carrinhos, pedidos e devoluções têm chave estrangeira para `PRODUTOS`. A listagem (`ProdutoRepository.listAtivos`) só traz ativos; `findById` traz também os inativos. Vendas novas chamam `Produto.exigirDisponivel()` (carrinho e pedido). O `update` preserva o `ativo` gravado. Reativação: `Produto.reativar()`, `PUT /produtos/{id}/reativar` e o painel `/web/produtos/desativados` (`GET /produtos/desativados` e as rotas web são só `PRODUTO_WRITE`; a regra da lista vem antes do `GET /produtos/**` público).
- Checkout: o bloco de cartão (`fieldset[data-cartao]`) só aparece e só é enviado com pagamento por cartão; bandeiras em `static/assets/bandeiras/` (marcas simples próprias, não os logos oficiais).
- **Login com Google** (só web, só cliente): `oauth2Login` do Spring com OIDC (`openid email profile`), PKCE e `nonce`. O pedido de autorização fica num cookie assinado (`CookieOAuth2AuthorizationRequestRepository`, 5 min, `SameSite=Lax`, só no callback), **nunca na `HttpSession`**, e os tokens do Google não são guardados (`OAuth2AuthorizedClientRepository` que descarta). O `LoginExternoSucessoHandler` converte o `OidcUser` em `IdentidadeExterna` e chama o `LoginExternoService`: vínculo `(provedor, sub)` existente abre a sessão normal (JWT + refresh + `Sessao`); e-mail novo cria um `LoginExternoPendente` (30 min, uso único, só o hash do token; o token vai no cookie `login_externo`) e leva a `/web/cadastro/google` para CPF, nascimento, sexo, celular e username; e-mail de cliente local leva a `/web/login/google/vincular` e **só vincula com a senha da conta** (evita tomada de conta). E-mail não verificado pelo Google, e-mail de funcionário ou cliente já vinculado a outra conta Google: recusado (`/web/login?google=recusado`). Nenhum `Cliente` parcial: o cliente só é criado na conclusão do cadastro, sem senha (`senha` é opcional para quem tem vínculo, regra `@CredencialObrigatoria` no domínio, V53). Depois do callback o handler redireciona a `/web/login/google/concluido` (meta refresh), porque os cookies `SameSite=Strict` não seguem num redirect vindo do Google. Nada de e-mail, `sub` ou token em log.
- Login web fora de HTTPS/`localhost` (ex.: VM de teste em `http://<IP>`): defina `AUTH_COOKIE_SECURE=false` (o navegador descarta cookie `Secure` em HTTP). Sem contexto seguro não há `navigator.locks`; o `web-auth.js` usa então um lease no `localStorage` (só id da aba e prazo, nunca tokens) para uma aba renovar por vez. Produção sempre em HTTPS com `AUTH_COOKIE_SECURE=true`.
- Detalhes nos agentes `frontend-analista` e `frontend-desenvolvedor`.

## Skills do projeto (`.claude/skills/`)

- `tributacao-brasileira`: legislação fiscal do negócio (Simples Nacional, imunidade dos livros, ICMS em SP e interestadual, DIFAL, NCM/CEST/CFOP, IBS/CBS, obrigações acessórias), com fonte primária e data em cada regra, decisões do contador e pendências. Use antes de escolher qualquer código fiscal ou regra de nota.
- `melhor-envio`: integração com a API do Melhor Envio (carrinho com nota fiscal x declaração de conteúdo, remoção, compra, etiquetas, prazos, mapeamento para o `GatewayFrete`). Use ao planejar, implementar ou revisar frete, envio e etiquetas.
- `sysvelox-nfe`: integração com a SysVelox Fiscal API para NF-e (autenticação, payload, status, webhooks, cancelamento, IBS/CBS na API, mapeamento do nosso domínio), com snapshot datado do OpenAPI. Use ao planejar, implementar ou revisar a emissão de notas.
- Regra comum: **nunca inventar** parâmetro de API, alíquota, código ou prazo. O que não estiver confirmado na skill é pendência, não suposição. Decisão fiscal só entra no sistema depois de registrada em `tributacao-brasileira/decisoes-do-contador.md`.

## Agentes do projeto (`.claude/agents/`)

- `backend-analista` / `backend-desenvolvedor`: análise (sem editar) e implementação TDD do back-end.
- `frontend-analista` / `frontend-desenvolvedor`: análise (sem editar) e implementação TDD das telas Thymeleaf.
- `backend-revisor` / `frontend-revisor`: code review (sem editar) de diffs, commits ou branches, com achados priorizados por gravidade e `arquivo:linha`. Use antes de commitar ou mergear.
- Cada agente traz o recorte deste arquivo de que precisa; **este arquivo prevalece**. Ao mudar uma regra aqui, atualize o agente correspondente (e vice-versa).

## Como trabalhar comigo (agente)

1. Para tarefas não triviais, apresente um plano curto (incluindo os casos de teste) antes de editar e espere aprovação.
2. Implemente em ciclos TDD (Red → Green → Refactor); veja a seção de TDD acima.
3. Faça mudanças pequenas e focadas; não refatore código fora do escopo pedido.
4. Rode `./mvnw test` ao final e informe o resultado.
5. Não faça `git commit`/`push` sem pedido. Quando pedirem, use o padrão do repo: `(feat)`, `(ref)`, `(fix)`, `(chore)`, `(test)`, `(docs)` + descrição em português. Ex.: `(feat) Implementação de estorno parcial via Asaas`.
6. Ao mudar comportamento, endpoint ou variável de ambiente, atualize o `README.md` do projeto Java e, se for convenção nova, este arquivo.
7. Mantenha `docs/refatoracao-clean-architecture.md` atualizado ao fim de cada etapa (estado da suíte, decisões, pendências).
8. Não altere arquivos que o usuário está editando no momento (código incompleto que não compila). Avise e, se precisar rodar testes, use uma cópia isolada do projeto.
9. Ao encontrar um bug fora do escopo da tarefa, registre e proponha a correção em vez de corrigir sem pedido.
