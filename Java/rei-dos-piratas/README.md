# Rei dos Piratas — API e painel web

> Back-end do e-commerce **Rei dos Piratas**, uma loja de mangás novos e usados com foco em One Piece. A loja hoje vende pela [Shopee](https://shopee.com.br/rei_dos_piratas).

Este projeto Spring Boot tem duas frentes:

- uma **API REST**, consumida pelo [app mobile](https://github.com/FIAP-1TDSPS-2024/rei-dos-piratas-mobile);
- o **painel web Thymeleaf**, com a área do funcionário e a área do cliente.

O objetivo, o escopo e o diagrama de arquitetura estão no [README principal](../../README.md). As convenções de código estão em [AGENTS.md](../../AGENTS.md).

---

## Stack

| Item | Versão |
|---|---|
| Java | 21 |
| Spring Boot | 3.3.4 (Web, Data JPA, Security, Validation, HATEOAS, Thymeleaf) |
| Spring Cloud | 2023.0.5 (OpenFeign) |
| Spring Cloud AWS | 3.2.1 (SQS) |
| Banco | PostgreSQL 18 · H2 em modo PostgreSQL nos testes |
| Migrations | Flyway (`src/main/resources/db.migracao` e, só para PostgreSQL, `db.migracao-postgresql`) |
| Autenticação | JWT (jjwt 0.12.5) + refresh token + sessões persistidas |
| Documentação | springdoc-openapi 2.6 (Swagger UI) |
| Logs | Logback + logstash-logback-encoder 8.0 (JSON) |
| Testes | JUnit 5, Mockito, ArchUnit 1.3, WireMock 3.9, JaCoCo 0.8 |

Organização em Clean Architecture (`domain`, `application`, `interfaces` e `infrastructure`), com as regras de camada verificadas pelo `ArquiteturaTest`.

---

## Como executar

### Pré-requisitos

- JDK 21
- Docker, para o PostgreSQL local

Os comandos abaixo rodam a partir de `Java/rei-dos-piratas`. No PowerShell, use `.\mvnw.cmd`.

```bash
docker compose up -d postgres     # PostgreSQL local na porta 5432
./mvnw spring-boot:run            # sobe a aplicação em http://localhost:8080
```

As variáveis de ambiente podem ficar num arquivo `.env`. O `compose.yaml` já o referencia, e ele **nunca é versionado**.

### Variáveis de ambiente

| Grupo | Variáveis | Observação |
|---|---|---|
| Banco | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED` | `FLYWAY_ENABLED=true` aplica as migrations na subida |
| JWT | `JWT_SECRET`, `JWT_EXPIRATION` | `JWT_SECRET` é obrigatória: use um valor longo e aleatório. Expiração padrão: 900000 ms |
| Login com Google | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REDIRECT_URI` | Credenciais OAuth do Google Cloud Console. Redirect padrão: `{baseUrl}/login/oauth2/code/google`; em produção, informe a URL pública HTTPS cadastrada. Veja [Login com Google](#login-com-google) |
| Asaas | `COBRANCA_URL`, `COBRANCA_API_KEY` | Sandbox: `https://api-sandbox.asaas.com` |
| S3 (notas fiscais) | `S3_BUCKET_NAME_NOTAS_FISCAIS` | Bucket privado do XML autorizado das NF-e (guarda legal). Sem ele, a consulta da nota responde `502` ao tentar guardar o XML |
| S3 | `S3_BUCKET_NAME_PRODUTOS`, `AWS_REGION`, `IMAGENS_URL_BASE` | Bucket das imagens de produto. `IMAGENS_URL_BASE` é o endereço público delas (ex.: `https://xxxx.cloudfront.net`); vazio, usa `https://<bucket>.s3.<região>.amazonaws.com`. A leitura de `produtos/*` precisa ser pública (ver [Imagem do produto](#imagem-do-produto-s3)). Sem ele o upload responde `502` ("não configurado"). Credenciais pela cadeia padrão da AWS (IAM role em produção) |
| ViaCEP | `CEP_URL` | Padrão: `https://viacep.com.br`. Consulta de CEP no cadastro de endereço |
| Melhor Envio | `ME_URL`, `ME_CLIENT_ID`, `ME_SECRET`, `ME_REDIRECT_URI`, `ME_SERVICE_DEVOLUCAO` | `ME_SERVICE_DEVOLUCAO` é o id do serviço de entrega usado no frete reverso |
| SysVelox (NF-e) | `SYSVELOX_URL`, `SYSVELOX_API_KEY`, `SYSVELOX_COMPANY_ID` | Padrão da URL: `https://api.sysvelox.com`. A chave (`sk_test_`/`sk_live_`) define o ambiente. A nota de venda é emitida depois da confirmação do pagamento |
| Indicadores da NF-e | `NFE_MODALIDADE_FRETE`, `NFE_INDICADOR_PRESENCA` | Padrões provisórios `0` (frete contratado pela loja) e `2` (venda pela internet), até a confirmação do contador |
| Parcelamento | `PAGAMENTO_PARCELAMENTO_VALOR_MINIMO`, `PAGAMENTO_PARCELAMENTO_MAX_PARCELAS` | Padrões: `100.00` (abaixo disso, só à vista) e `3` parcelas |
| Boleto | `PAGAMENTO_BOLETO_DIAS_VENCIMENTO` | Padrão: `3` dias corridos |
| Expiração de pendências | `EXPIRACAO_ENABLED`, `EXPIRACAO_INTERVALO`, `PEDIDO_CARTAO_MINUTOS_SEM_RESPOSTA`, `CADASTRO_PENDENTE_DIAS_EXPIRACAO` | Rotina a cada `PT10M` (padrão). Pedido (cartão, PIX ou boleto) sem cobrança há mais de `30` minutos (o Asaas não respondeu na criação): se a cobrança existe no Asaas, o pedido segue aguardando o evento; se não existe, é cancelado, o estoque e o cupom voltam e o cliente recebe o e-mail de cancelamento. Cadastro com e-mail não confirmado há mais de `7` dias é apagado, liberando e-mail, CPF e usuário |
| E-mail (SMTP) | `EMAIL_HOST`, `EMAIL_PORT`, `EMAIL_USERNAME`, `EMAIL_PASSWORD`, `EMAIL_REMETENTE`, `EMAIL_NOME_REMETENTE`, `APP_URL_LOJA` | Envio dos e-mails transacionais (modelos HTML em `templates/email/`). Padrões: `smtp.gmail.com`, porta `587` com STARTTLS, remetente igual ao usuário, nome `Rei dos Piratas`, loja em `http://localhost:8080`. Sem usuário e senha a aplicação sobe, mas o envio responde `502`. No Gmail, use uma senha de app. Enviados hoje: confirmação de e-mail do cadastro e confirmação do pedido (quando o pagamento é confirmado, com itens, valores e o link `APP_URL_LOJA/web/conta/pedidos/{id}`) e nota fiscal (quando a NF-e de venda é autorizada, com o DANFE em PDF anexado; sem o DANFE, o e-mail sai sem anexo), pedido enviado (postado, com o código e o link de rastreio), pedido entregue, pedido cancelado pelo cliente ou funcionário (com o valor estornado, se havia pagamento) ou automaticamente (boleto/PIX vencido ou cartão recusado, com o motivo), devolução solicitada (com os itens), devolução concluída (com o valor estornado) e link para criar uma senha nova (60 minutos); falha no envio não desfaz o cadastro, o pagamento, a nota, o rastreio, o cancelamento, a devolução nem o pedido do link |
| SQS | `SQS_ENABLED`, `SQS_QUEUE_NAME_COBRANCA`, `SQS_QUEUE_NAME_NFE`, `SQS_QUEUE_NAME_RASTREIO`, `AWS_REGION` | Filas dos eventos do Asaas, dos eventos de NF-e da SysVelox e dos eventos de rastreio do Melhor Envio. Os listeners só existem com `SQS_ENABLED=true`. Região padrão: `sa-east-1`. Credenciais pela cadeia padrão da AWS (IAM role em produção). Ajuste fino: `SQS_MAX_CONCURRENT_MESSAGES`, `SQS_MAX_MESSAGES_PER_POLL`, `SQS_POLL_TIMEOUT`, `SQS_VISIBILITY_TIMEOUT` |
| Eventos | `EVENTOS_EXTERNOS_LEASE_SEGUNDOS` | Padrão: `300`. Lease que impede processar o mesmo evento em paralelo |
| Web | `AUTH_COOKIE_SECURE`, `APP_ALLOWED_ORIGINS`, `APP_SIMULADOR_EVENTOS` | Veja [Telas web](#telas-web-thymeleaf) |
| Datadog RUM | `DD_RUM_CLIENT_TOKEN`, `DD_RUM_APPLICATION_ID` | Opcionais |
| Logs | `JPA_SHOW_SQL` | Padrão: `false`. Use `true` só para depuração local |

### Migrations

- O schema é gerenciado só pelo Flyway (`ddl-auto=validate`), e os mesmos scripts rodam em PostgreSQL e no H2 dos testes.
- Nunca edite uma migration já aplicada: crie a próxima `V<n>__descricao.SQL`.
- A numeração é única para as duas pastas. `db.migracao-postgresql` guarda o que o H2 dos testes não aceita (hoje só a `V67`, com os índices trigram).
- A `V67` executa `CREATE EXTENSION IF NOT EXISTS pg_trgm`: o usuário do Flyway precisa de `CREATE` no banco, ou um administrador cria a extensão antes do deploy.
- Para validar as migrations num PostgreSQL real, use uma base **vazia e exclusiva de teste**, nunca a de produção:

```bash
./mvnw test -Dtest=DatabaseMigrationIntegrationTest -Dspring.profiles.active=postgresql-test
# requer TEST_DB_URL, TEST_DB_USER e TEST_DB_PASSWORD
```

- O GitHub Actions roda isso a cada push na `main` e em todo pull request (`.github/workflows/testes-postgresql.yml`), num PostgreSQL 18 descartável, junto com os testes de pesquisa. O `ProdutoPesquisaParecidaPostgresTest` (erro de digitação) só roda nesse perfil: no H2 ele é ignorado.

### Testes

```bash
./mvnw test                                  # suíte completa (H2; Asaas, Melhor Envio e SQS mockados)
./mvnw clean verify                          # build + testes + relatório JaCoCo em target/site/jacoco
node --test src/test/js/                    # testes do web-auth.js e do checkout.js
```

### Docker

O `Dockerfile` faz o build em múltiplos estágios (JRE 21, usuário não root, porta 8080) e **pula os testes**: eles precisam rodar no CI antes. O `buildspec.yml` da raiz gera a imagem no AWS CodeBuild e a publica no ECR.

---

## Documentação da API

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI: `http://localhost:8080/v3/api-docs`
- [Coleção do Postman](API%20Rei%20dos%20Piratas.postman_collection.json)

O JSON usa **snake_case**. As listagens paginadas aceitam `pageNumber` (padrão `0`) e `pageSize` (padrão `10`), e respondem `204` quando a página vem vazia.

Os erros seguem o `GlobalExceptionHandler`:

| Status | Quando acontece | Corpo |
|---|---|---|
| `400` | Validação | Mapa `{campo: mensagem}` |
| `400` | Regra de negócio, estoque insuficiente, status inválido e dado duplicado | `{message}` |
| `404` | Recurso não encontrado (inclusive recurso de outro cliente) | `{message}` |
| `401` | Não autenticado, credenciais inválidas ou assinatura de webhook inválida | |
| `403` | Sem permissão | |
| `422` | Pagamento com cartão recusado | |
| `502` | Falha do fornecedor externo (Asaas ou Melhor Envio) | |

### Autenticação

- **API e app:** `POST /auth/login` devolve o JWT e o refresh token. Envie `Authorization: Bearer <token>` nas chamadas.
- **Web:** usa cookies `HttpOnly` e CSRF, por `/web/auth/*`.
- As permissões vêm do perfil da conta (roles). O **cliente** tem `CARRINHO_MANAGE`, `ENDERECO_MANAGE`, `PEDIDO_CREATE`, `PEDIDO_READ`, `PEDIDO_PAGAMENTO` e `PEDIDO_CANCEL`. As roles de **funcionário** são `PRODUTO_WRITE`, `PEDIDO_WRITE` e `FUNCIONARIO_WRITE`, conforme o perfil.

## Endpoints

### Autenticação — `/auth`

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| POST | `/auth/login` | público | Login, que devolve o token e o refresh token. Cliente que ainda não confirmou o e-mail recebe `403` |
| POST | `/auth/cadastro` | público | Cadastro de cliente. Responde `201` sem tokens e envia um link de confirmação (24 h) para o e-mail; o login só funciona depois da confirmação |
| POST | `/auth/confirmacao-email/reenviar` | público | Envia um novo link de confirmação (`{"email": ...}`). Responde `202` exista ou não a conta; repetir em menos de 1 minuto não envia outro |
| POST | `/auth/senha/recuperar` | público | Esqueci minha senha (`{"email": ...}`): envia um link de uso único, válido por 60 minutos, para criar uma senha nova. Responde `202` exista ou não a conta; repetir em menos de 1 minuto não envia outro |
| POST | `/auth/senha/redefinir` | público | Senha nova pelo link (`{"token": ..., "senha": ...}`). Responde `204`, encerra todas as sessões do cliente e confirma o e-mail pendente. Link inválido, expirado ou já usado: `400`; senha fora da regra (8 a 20 caracteres): `400` sem gastar o link |
| POST | `/auth/refresh` | público | Renova o token pelo refresh token |
| POST | `/auth/logout` | autenticado | Revoga a sessão |

### Produtos — `/produtos`

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| GET | `/produtos` | público | Pesquisa os produtos **ativos** (paginado). Sem parâmetros, lista todos na ordem de cadastro. Ver [Pesquisa](#pesquisa-de-produtos) |
| GET | `/produtos/generos` | público | Gêneros cadastrados (`codigo` e `nome`), para montar o filtro |
| POST | `/produtos/generos` | `PRODUTO_WRITE` | Cadastra um gênero. Corpo `{"nome": "Ficção científica"}`; o código (`FICCAO_CIENTIFICA`) é gerado do nome (`201`). Nome repetido (sem diferenciar acento e maiúscula): `400` |
| PUT | `/produtos/generos/{codigo}` | `PRODUTO_WRITE` | Troca só o nome exibido; o código não muda |
| GET | `/produtos/series` | público | Séries cadastradas (`id` e `nome`), em ordem alfabética |
| POST | `/produtos/series` | `PRODUTO_WRITE` | Cadastra uma série. Corpo `{"nome": "One Piece"}` (`201`). Nome repetido (sem diferenciar acento e maiúscula): `400` |
| PUT | `/produtos/series/{id}` | `PRODUTO_WRITE` | Troca o nome da série |
| GET | `/produtos/autores?busca=od` | público | Até 10 autores de produtos ativos com esse trecho no nome (2 letras ou mais), para completar a digitação |
| GET | `/produtos/sugestoes?busca=nar` | público | Até 8 sugestões (`tipo`, `id` e `nome`) com todas as palavras no **nome** (2 letras ou mais), para o autocomplete da barra de pesquisa. Primeiro as séries com produto ativo (`tipo` = `SERIE`, `id` da série), depois os produtos ativos (`PRODUTO`) que não são volumes dessas séries. Em cada grupo, os que começam pelo texto vêm antes, e o "Volume 2" antes do "Volume 10" |
| GET | `/produtos/{id}` | público | Busca um produto |
| GET | `/produtos/imagem/visualizar?key={key}` | público | URL pública de uma imagem de produto (a mesma de `url_imagem`). Só aceita chaves `produtos/<uuid>/imagem.<png\|jpg\|webp>`: outra key responde `400` |
| POST | `/produtos/imagem/upload` | `PRODUTO_WRITE` | Corpo `{"content_type": "image/png"}` (PNG, JPEG ou WEBP). Devolve `key` e `url` (PUT, 5 min, presa ao `Content-Type`) para enviar a imagem direto ao S3. Formato não suportado: `400`; S3 indisponível ou bucket não configurado: `502` |
| POST | `/produtos` | `PRODUTO_WRITE` | Cria um produto. `informacao_fiscal_id` (perfil fiscal) é obrigatório |
| PUT | `/produtos` | `PRODUTO_WRITE` | Atualiza um produto, com o mesmo corpo do `POST` mais o `id` (também exige `informacao_fiscal_id`). Quem cadastrou, o `ativo` e o **`estoque`** não mudam por aqui: o `estoque` enviado é ignorado (use `PUT /produtos/estoque`) |
| PUT | `/produtos/estoque` | `PRODUTO_WRITE` | Muda o estoque de um produto. Ver [Estoque](#estoque) |
| GET | `/produtos/desativados` | `PRODUTO_WRITE` | Pesquisa os produtos desativados com `busca`, `autor`, `genero`, `ordenarPor` e `direcao` (paginado; `204` se não houver) |
| PUT | `/produtos/{id}/reativar` | `PRODUTO_WRITE` | Devolve o produto à loja (`204`; repetir não é erro; id inexistente: `404`) |
| DELETE | `/produtos/{id}` | `PRODUTO_WRITE` | **Desativa** o produto (não apaga): sai da listagem e das vendas novas, mas continua nos pedidos, carrinhos e devoluções. Repetir não é erro; id inexistente: `404` |

### Estoque

`PUT /produtos/estoque` aceita **um** dos dois formatos:

| Corpo | Efeito |
|---|---|
| `{"produto_id": 7, "ajuste": -2}` | Soma ou subtrai do estoque atual. Se fosse ficar negativo: `400`, nada é gravado |
| `{"produto_id": 7, "estoque": 13, "estoque_esperado": 10}` | Grava `13` só se o estoque ainda for `10`. Se já for outro: `409` com `message` e `estoque_atual`, nada é gravado |

Resposta: `produto_id`, `estoque_anterior`, `estoque`, `funcionario` e `atualizado_em`. Sem resposta do servidor, não repita um `ajuste` (somaria duas vezes): consulte o produto antes. Toda mudança (manual, venda, cancelamento e devolução) fica em `MOVIMENTACOES_ESTOQUE`.

> **Antes do deploy:** a migration `V70` proíbe estoque negativo e falha se houver algum gravado. Confira com `SELECT id, nome, estoque FROM PRODUTOS WHERE estoque < 0`.

### Pesquisa de produtos

`GET /produtos?busca=one piece&autor=oda&genero=AVENTURA&precoMin=20&precoMax=80&ordenarPor=PRECO&direcao=ASC`

| Parâmetro | Regra |
|---|---|
| `busca` | 2 a 100 caracteres. Todas as palavras precisam aparecer no nome ou na descrição, em qualquer ordem, inteiras ou em parte |
| `autor` | Trecho do nome do autor (até 100 caracteres) |
| `genero` | Código de um gênero; repita o parâmetro para vários (`genero=ACAO&genero=DRAMA`). Acha o produto que tem **pelo menos um** deles, não só como principal |
| `serie` | Id da série. Sem `ordenarPor`, os volumes vêm em ordem de número (os sem número, no fim). Série que não existe responde `400` |
| `precoMin`, `precoMax` | Limites incluídos; não negativos, e o mínimo não passa do máximo |
| `condicao` | `NOVO` ou `USADO` |
| `emPromocao` | `true`: só com `preco_original` acima do `preco` |
| `emEstoque` | `true`: só com estoque |
| `ordenarPor` | `PRECO`, `AUTOR` ou `GENERO` (gênero principal) |
| `direcao` | `ASC` (padrão) ou `DESC` |
| `pageNumber`, `pageSize` | `pageSize` acima de 100 vale 100; página negativa ou tamanho menor que 1 respondem `400` |

- Acento e maiúscula não fazem diferença: `edicao` acha "Edição". `%` e `_` são texto comum.
- Todos os filtros são opcionais e se combinam. Filtro inválido responde `400`; sem resultado, `204`.
- A resposta traz `total_items`, o total de produtos da pesquisa (as outras listas paginadas também).
- **Erro de digitação:** se nada tiver o texto pedido, a pesquisa tenta grafias parecidas (`narto` acha "Naruto") e responde com o cabeçalho `X-Busca-Aproximada: true`. Sem `ordenarPor`, o mais parecido vem antes. Só vale para palavras de 4 letras ou mais e só no PostgreSQL (`pg_trgm`); erros maiores, como `peice` por `piece`, não são achados.

### Gêneros do produto

- Um produto tem vários gêneros (tabelas `GENEROS` e `PRODUTO_GENERO`). `categoria` é o gênero **principal** e sempre faz parte da lista.
- Leitura: `"generos": [{"codigo": "ACAO", "nome": "Ação"}]`. Escrita (`POST`/`PUT /produtos`): `"generos": ["ACAO", "DRAMA"]`.
- Sem `generos` na requisição, o cadastro usa só o principal e a edição mantém os gêneros atuais. Lista vazia deixa só o principal. Código que não existe responde `400`.
- Gênero cadastrado pelo painel ou pela API vale como gênero adicional. Para ser o **principal**, precisa também existir em `CategoriaEnum`. Não há exclusão de gênero.
- Nas condições de cupom, `PRODUTO_GENERO` olha todos os gêneros do produto e `PRODUTO_CATEGORIA`, só o principal.

### Série do produto

- Opcional: um produto pode ter uma série (tabela `SERIES`) e, com ela, o número do volume (de 1 a 9999). Volume sem série responde `400`.
- Leitura: `"serie": {"id": 5, "nome": "One Piece"}, "numero_volume": 100` (os dois nulos sem série). Escrita (`POST`/`PUT /produtos`): `"serie_id": 5, "numero_volume": 100`.
- Na edição, sem `serie_id` a série e o volume atuais ficam como estão; `"serie_id": 0` tira o produto da série. Ao informar `serie_id`, mande também o `numero_volume`: sem ele, o produto fica sem número.
- Não há exclusão de série. Produtos cadastrados antes da `V69` começam sem série.

### Produto desativado

- O JSON do produto traz `ativo`. `GET /produtos/{id}` continua devolvendo produto desativado (com `ativo: false`), porque pedidos e devoluções antigos o exibem.
- Adicionar ao carrinho ou fazer pedido com produto desativado responde `400` ("O produto … não está mais disponível."). Isso vale também para o item que já estava no carrinho antes da desativação. Remover do carrinho continua funcionando.
- Editar um produto desativado não o reativa. Para reativar: `PUT /produtos/{id}/reativar` ou, no painel, "Produtos desativados" (`/web/produtos/desativados`) → "Reativar". O detalhe de um produto desativado também mostra "Reativar" ao funcionário.

### Imagem do produto (S3)

- O produto guarda só a **chave** do objeto em `endereco_imagem` (`produtos/<uuid>/imagem.<ext>`), nunca a URL. A leitura (`GET /produtos`, `GET /produtos/{id}`) devolve também `url_imagem`, a URL pública e fixa da imagem (`IMAGENS_URL_BASE` + chave).
- Fluxo de envio: `POST /produtos/imagem/upload` → `PUT` do arquivo na `url` com o mesmo `Content-Type` → `POST`/`PUT /produtos` com a `key` em `endereco_imagem`.
- Ao criar o produto, ou ao trocar a imagem, a chave precisa ter o formato acima e o arquivo precisa já estar no bucket. Se não estiver: `400` ("ainda não foi enviada"). O arquivo também precisa ser PNG, JPEG ou WEBP de verdade e ter no mínimo **500 x 500 pixels** (exigência do Google Merchant a partir de 31/01/2027); senão, `400`. Produto já cadastrado com imagem menor continua editável: a regra vale só para imagem nova.
- Produtos antigos com URL completa continuam exibidos como estão (legado); a chave só é exigida quando a imagem é trocada.
- A leitura do produto não consulta o S3. `url_imagem` só vem nulo se não houver imagem ou se o endereço das imagens não estiver configurado.
- **Acesso no S3:** só a leitura de `produtos/*` é pública; o envio continua exigindo URL pré-assinada. De preferência, CloudFront com o bucket privado. Com o bucket público, libere só `s3:GetObject` em `produtos/*`, sem `s3:ListBucket`. Nunca aplique isso ao bucket das notas fiscais.
- O bucket precisa de **CORS** liberando `PUT` da origem do site com o header `Content-Type`, senão o navegador bloqueia o envio.

### Informações fiscais — `/informacoes-fiscais` (`PRODUTO_WRITE`)

Perfis fiscais reutilizados pelos produtos na emissão da nota (vários produtos : 1 perfil). No Simples Nacional o imposto não é calculado por nota: o perfil só traz a classificação.

| Método | Endpoint | Descrição |
|---|---|---|
| GET | `/informacoes-fiscais` | Lista os perfis (paginado; `204` se não houver) |
| GET | `/informacoes-fiscais/catalogo` | Códigos cadastrados para montar um perfil: NCM, origem, CFOP, CSOSN, CST de PIS/COFINS, CEST e unidade |
| GET | `/informacoes-fiscais/{id}` | Busca um perfil |
| POST | `/informacoes-fiscais` | Cria um perfil (`201`) |
| PUT | `/informacoes-fiscais/{id}` | Atualiza um perfil; vale para todos os produtos que o usam |
| DELETE | `/informacoes-fiscais/{id}` | Exclui um perfil sem produtos (`204`); em uso responde `400` |

- **Corpo do POST/PUT:** `nome`, `descricao`, `ncm_id`, `origem_id`, `cfop_estadual_id`, `cfop_interestadual_id`, `csosn_id`, `unidade_id`, `cst_pis_id`, `cst_cofins_id` e `cest_id` (opcional).
- **Ids dos códigos:** o id é o próprio número oficial (ex.: `ncm_id: 49030000`, `cst_pis_id: 49`). Só a unidade usa id de cadastro. A resposta traz cada código com `codigo` já formatado como vai na nota (com zeros à esquerda; na unidade, a sigla).
- **Regras (`400`, mensagem por campo):**
  - código inexistente;
  - CFOP do mesmo estado precisa começar com 5, e o de outros estados com 6;
  - CSOSN 300 (imune) só com NCM de livros, jornais e periódicos (4901, 4902 ou 4903);
  - nome repetido.
- **Carga inicial (migration `V45`):**
  - os códigos oficiais de origem, CSOSN e CST de PIS/COFINS;
  - um recorte de NCM e CFOP com o que a loja vende;
  - o perfil "Padrão Shopee", com a configuração atual da Shopee (NCM 49030000, origem 0, CFOP 5102/6102, CSOSN 102, UN, PIS/COFINS 49). Os produtos que já existiam ficaram com esse perfil.

### Cupons — `/cupons` (`CUPOM_WRITE`)

Cupons de desconto nos itens ou no frete, com condições por produto, pedido e cliente (grupos: E dentro do grupo, OU entre grupos; sem grupos o cupom vale para qualquer pedido). O cliente usa o cupom no pedido pelo `codigo_cupom` (ver Pedidos).

| Método | Endpoint | Descrição |
|---|---|---|
| GET | `/cupons` | Lista os cupons, do mais recente ao mais antigo (paginado; `204` se não houver) |
| GET | `/cupons/catalogo` | Campos (tipo e valores aceitos) e operadores (tipos aceitos e aridade) para montar as condições |
| GET | `/cupons/{id}` | Busca um cupom |
| POST | `/cupons` | Cria um cupom ativo e sem usos (`201`) |
| PUT | `/cupons/{id}` | Atualiza; cupom já usado só aceita descrição, `valido_ate` e limites |
| PUT | `/cupons/{id}/desativar` | Desativa (deixa de valer em pedidos novos) |
| PUT | `/cupons/{id}/reativar` | Reativa |

- **Corpo do POST/PUT:** `codigo`, `descricao`, `alvo` (`ITENS`/`FRETE`), `tipo_desconto` (`PERCENTUAL`/`VALOR_FIXO`), `valor`, `valor_maximo_desconto` (só no percentual), `valido_de` e `valido_ate` (instantes ISO; o fim não é incluído), `limite_usos`, `limite_usos_por_cliente` e `grupos: [{"condicoes": [{"campo", "operador", "valor"}]}]`.
- **Valor da condição:** texto lido pelo tipo do campo (número, data `AAAA-MM-DD`, `true`/`false`, constante do enum); listas separadas por `;` em `EM_LISTA`/`FORA_DA_LISTA` e `mínimo;máximo` em `ENTRE`.
- **Erros (`400`):** dados inválidos (mensagem por campo), condição inválida, código repetido, alteração travada de cupom usado.
- O catálogo de campos e operadores muda só por migration (`V59`).

### Carrinho — `/carrinho` (cliente)

| Método | Endpoint | Descrição |
|---|---|---|
| GET | `/carrinho` | Mostra o carrinho do cliente logado |
| PUT | `/carrinho/adicionar` | Adiciona um item (`produto_id`, `quantidade`); soma na linha do produto. A quantidade final (já no carrinho + nova) não pode passar do estoque (`400`) |
| PUT | `/carrinho/quantidade` | Troca a quantidade de um item que já está no carrinho (`produto_id`, `quantidade`); `0` tira o item. Aumentar exige produto ativo e estoque; diminuir sempre funciona |
| PUT | `/carrinho/remover` | Remove unidades de um item |
| PUT | `/carrinho/limpar` | Esvazia o carrinho |
| PUT | `/carrinho/finalizar` | Gera o pedido a partir do carrinho. Corpo JSON: `frete_service_id`, `endereco_entrega_id`, `tipo_pagamento` e `codigo_cupom` (opcional). Cartão ainda não é aceito aqui: use o `POST /pedidos` |

Todas as rotas exigem `ENDERECO_MANAGE`.

### Endereços e cartões (cliente)

| Método | Endpoint | Descrição |
|---|---|---|
| GET | `/enderecos` | Lista os endereços ativos do cliente logado |
| GET | `/enderecos/{id}` | Busca um endereço do cliente |
| POST | `/enderecos` | Cria um endereço: rua, bairro, cidade e estado vêm do CEP (ViaCEP) e substituem os enviados; no CEP geral valem rua e bairro informados. CEP inexistente: `400` |
| PUT | `/enderecos/{id}` | Atualiza um endereço |
| GET | `/cartoes` | Lista os cartões salvos: id, bandeira e 4 últimos dígitos |

- Todas as rotas exigem `ENDERECO_MANAGE`, e os funcionários recebem `403`.
- O token do Asaas nunca sai da API: o app usa o `id` do cartão como `cartao_id` no pedido.
- Não há endpoint para cadastrar cartão: a tokenização acontece dentro do pedido.

### Frete — `/frete`

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| POST | `/frete` | público | Cota as opções de frete (Melhor Envio) para um CEP e uma lista de produtos |

### Pedidos — `/pedidos`

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| GET | `/pedidos` | `PEDIDO_READ` | Lista os pedidos do cliente logado (paginado) |
| GET | `/pedidos/status/{status}` | `PEDIDO_WRITE` | Lista os pedidos por status (funcionário, paginado) |
| GET | `/pedidos/{id}` | `PEDIDO_READ` | Busca um pedido (o dono ou um funcionário) |
| GET | `/pedidos/{id}/pix-qrcode` | `PEDIDO_READ` | QR Code e copia-e-cola do PIX |
| GET | `/pedidos/{id}/boleto` | `PEDIDO_READ` | Linha digitável, código de barras, URL e vencimento do boleto |
| GET | `/pedidos/{id}/nota-fiscal/danfe` | `PEDIDO_READ` | PDF do DANFE da NF-e de venda, depois da autorização (só o dono do pedido ou funcionário; `400` antes da autorização, `404` se o pedido não tem nota) |
| GET | `/pedidos/{id}/estornos` | `PEDIDO_READ` | Estornos do pedido |
| POST | `/pedidos/simulacao` | `PEDIDO_CREATE` | Prévia do pedido: frete, desconto do cupom e total, sem criar o pedido, sem baixar estoque e sem reservar o cupom (mesmo corpo do `POST /pedidos`) |
| POST | `/pedidos` | `PEDIDO_CREATE` | Faz o pedido com PIX, boleto ou cartão (salvo ou novo, parcelado ou à vista); `codigo_cupom` opcional |
| PUT | `/pedidos/cancelamento/{id}` | `PEDIDO_CANCEL` | Cancela o pedido: estorna se já foi pago, ou cancela a cobrança pendente |
| PUT | `/pedidos/organizar-pedidos` | `PEDIDO_WRITE` | Cria no Melhor Envio o envio dos pedidos pagos, com a chave da NF-e autorizada, e compra o frete (corpo: lista de ids). Pedido sem nota autorizada: nada é feito e a resposta lista os ids |
| PUT | `/pedidos/gerar-etiquetas` | `PEDIDO_WRITE` | Gera as etiquetas no Melhor Envio |
| PUT | `/pedidos/imprimir-etiquetas` | `PEDIDO_WRITE` | Devolve o link de impressão das etiquetas |

**Cupom no pedido** (um por pedido): `codigo_cupom` no corpo (maiúsculas e espaços não importam). Cupom inexistente, inativo, fora da validade, esgotado, no limite do cliente ou que não se aplica: `400` e nada é gravado. O desconto dos itens é rateado entre os itens elegíveis (`produtos_adicionados[].valor_desconto`); o de frete desconta o frete. A resposta traz `codigo_cupom`, `desconto_itens` e `desconto_frete`; `valor_frete` é o frete cheio e `valor_total` já vem com o desconto (é o valor cobrado no Asaas e a base do parcelamento). O uso do cupom é reservado na mesma transação que grava o pedido e volta ao cupom em qualquer cancelamento (pelo cliente, por vencimento, por recusa do cartão); a devolução não devolve o uso. Na devolução, o reembolso de cada item é o valor pago por ele (com desconto), proporcional às unidades devolvidas; no arrependimento do pedido inteiro entra o frete efetivamente pago. Na NF-e de venda o desconto dos itens vai em `items[].discount_cents` e o desconto de frete, por enquanto, como frete líquido (decisão D-07 pendente com o contador).

O status do pedido avança sozinho pelos eventos do Asaas (pagamento) e do Melhor Envio (postagem e entrega). Não há endpoint para marcar pagamento ou envio manualmente.

O campo `nota_fiscal` da resposta traz a chave de acesso da NF-e de venda, só depois de autorizada (antes, `null`). A NF-e de venda é solicitada quando o pagamento é confirmado e enviada à SysVelox logo depois; se o emissor falhar, o pagamento continua válido e a nota é reenviada no próximo evento de pagamento. No painel, o detalhe do pedido mostra a situação da nota e o botão "Consultar situação", que consulta a SysVelox e guarda o XML autorizado no S3. O envio só é criado no Melhor Envio quando a nota está autorizada. Cancelar um pedido pago ainda não enviado cancela também a nota (se a SysVelox recusar, por exemplo fora do prazo de 24 h, o pedido continua cancelado, aparece em destaque no painel e o detalhe oferece uma nova tentativa). O cliente baixa o DANFE no detalhe do pedido da área do cliente. O webhook da SysVelox ainda não existe.

### Devoluções — `/devolucoes`

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| POST | `/devolucoes` | `PEDIDO_READ` | O cliente solicita a devolução de itens de um pedido entregue |
| GET | `/devolucoes` | `PEDIDO_WRITE` | Lista as devoluções (paginado) |
| GET | `/devolucoes/{id}` | `PEDIDO_READ`/`PEDIDO_WRITE` | Busca uma devolução (cliente: só dos próprios pedidos; senão `404`) |
| GET | `/devolucoes/status/{status}` | `PEDIDO_WRITE` | Lista por status (paginado) |
| GET | `/devolucoes/pedido/{pedidoId}` | `PEDIDO_READ`/`PEDIDO_WRITE` | Devoluções de um pedido (paginado; cliente: só dos próprios pedidos) |
| GET | `/devolucoes/pedido/{pedidoId}/todas` | `PEDIDO_READ`/`PEDIDO_WRITE` | Todas as devoluções de um pedido (cliente: só dos próprios pedidos) |
| PUT | `/devolucoes/{id}/aprovar` | `PEDIDO_WRITE` | Aprova e cria o envio reverso (status `PREPARANDO_RETORNO`) |
| PUT | `/devolucoes/{id}/recusar` | `PEDIDO_WRITE` | Recusa a devolução |
| PUT | `/devolucoes/organizar-devolucoes` | `PEDIDO_WRITE` | Paga o frete de retorno das devoluções em `PREPARANDO_RETORNO` (corpo: lista de ids) e as leva para `AGUARDANDO_POSTAGEM_RETORNO` |
| PUT | `/devolucoes/{id}/concluir` | `PEDIDO_WRITE` | Conclui a devolução recebida (`RETORNADO`) e estorna o cliente. Com `?devolver_ao_estoque=true`, os itens voltam ao estoque (padrão: não voltam) |

No `organizar-devolucoes`, só os ids no status elegível são processados. Se o Melhor Envio devolver erro, os status não avançam: a resposta é `400` para erro do fornecedor e `502` para falha de comunicação.

### Clientes e funcionários

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| GET | `/clientes` | `FUNCIONARIO_READ` | Lista os clientes (paginado) |
| GET | `/clientes/{id}` | autenticado | Busca um cliente (cliente: só o próprio cadastro; senão `404`) |
| PUT | `/clientes` | cliente | Atualiza os dados do próprio cliente logado |
| DELETE | `/clientes` | cliente | Desativa a própria conta |
| GET | `/funcionarios` | `FUNCIONARIO_READ` | Lista os funcionários (paginado) |
| GET | `/funcionarios/{id}` | `FUNCIONARIO_READ` | Busca um funcionário |
| POST | `/funcionarios` | `FUNCIONARIO_WRITE` | Cria um funcionário |
| PUT | `/funcionarios` | `FUNCIONARIO_WRITE` | Atualiza um funcionário |
| PUT | `/funcionarios/{id}` | `FUNCIONARIO_WRITE` | Ativa ou desativa um funcionário |

O primeiro administrador vem da migration (`admin@reidospiratas.com.br`). Troque a senha dele antes de usar o sistema em qualquer ambiente compartilhado.

### Webhooks e saúde

| Método | Endpoint | Descrição |
|---|---|---|
| GET | `/health` | Health check |

Os eventos de cobrança do **Asaas** não chegam por HTTP: eles entram pela fila **SQS** (`SQS_QUEUE_NAME_COBRANCA`). Os eventos de NF-e da **SysVelox** (`nfe.authorized`, `nfe.rejected`, `nfe.cancelled`) também chegam por SQS, na fila `SQS_QUEUE_NAME_NFE`, depois de uma Lambda validar a assinatura do webhook; a nota é atualizada como na consulta do painel. Os eventos de rastreio do **Melhor Envio** seguem o mesmo caminho, na fila `SQS_QUEUE_NAME_RASTREIO` (detalhes em [Frete e rastreio](#frete-e-rastreio-melhor-envio)).

---

## Regras de pagamento e estorno (Asaas)

### Cartão de crédito

- O Asaas exige o IP do comprador (`remoteIp`) na tokenização e na cobrança. A API usa o primeiro IP do `X-Forwarded-For`; sem esse header, usa o IP da conexão. O proxy precisa repassar o header.
- O pedido é gravado antes da cobrança, e o resultado é registrado depois, em outra transação (cartão, PIX e boleto, também pelo `PUT /carrinho/finalizar`). Assim nunca existe cobrança sem pedido, e uma compra não espera o Asaas responder à outra. Se o Asaas responder com erro, o pedido fica `CANCELADO` e o estoque e o cupom voltam; se não responder, fica aguardando o evento ou a rotina de expiração.

Respostas do `POST /pedidos` com cartão:

| Resultado | Resposta | Pedido | Pagamento |
|---|---|---|---|
| Aprovado | `201` | | `CONFIRMADO` |
| Em análise de risco | `201` | | `PENDENTE` |
| Recusado | `422` | `CANCELADO` (estoque devolvido) | `RECUSADO` |
| Erro do Asaas que não é recusa | `502` | `CANCELADO` (estoque devolvido) | `CANCELADO` |
| Sem resposta (timeout) | `201` | `AGUARDANDO_PAGAMENTO` | `PENDENTE` |

- No timeout, não há nova tentativa, para evitar cobrança duplicada: o webhook confirma o resultado depois. O timeout de leitura do cliente do Asaas é de 60 s.
- Sandbox: o cartão `4444 4444 4444 4444` (validade futura, CCV `123`) é aprovado. Os cartões `5184019740373151` e `4916561358240741` são recusados de propósito.

### Boleto e PIX

- O boleto vence em `PAGAMENTO_BOLETO_DIAS_VENCIMENTO` dias. O registro é cancelado 1 dia depois do vencimento, então ele não pode mais ser pago. O estoque fica reservado durante esse prazo.
- Cobrança vencida (boleto ou PIX) cancela o pedido e devolve o estoque.
- Pagamento que chega com o pedido já cancelado não reativa o pedido: ele é estornado automaticamente.
- Sandbox: `POST /v3/sandbox/payment/{id}/confirm`, na API do Asaas, simula o pagamento do boleto.

### Estornos

- **Cancelamento de pedido pago:** estorna o valor total, frete incluído.
- **Devolução:** o estorno acontece quando o funcionário conclui a devolução. O valor é o dos itens devolvidos, pelo preço pago; no arrependimento do pedido inteiro, entra também o frete de ida. O frete de volta é sempre da loja.
- **PIX e cartão:** são estornados pela API. No cartão, o estorno pode levar até 10 dias úteis para aparecer na fatura.
- **Boleto:** o Asaas gera um link em que o cliente informa os dados bancários (estorno `AGUARDANDO_CLIENTE`).
- **Status do estorno:** `SOLICITADO`, `EM_ANDAMENTO`, `AGUARDANDO_CLIENTE`, `CONCLUIDO`, `NEGADO` ou `FALHOU`. Os dois últimos precisam de ação manual no painel do Asaas (ex.: saldo insuficiente para estornar um PIX).

## Frete e rastreio (Melhor Envio)

- Para comprar e imprimir etiquetas, a conta da integração precisa estar autorizada no Melhor Envio, com token e refresh token válidos.
- O webhook de rastreio não chega mais por HTTP (o antigo `POST /rastreio/webhook` foi removido). Uma Lambda, fora deste repositório, valida o `x-me-signature` (Base64 do HMAC-SHA256 do corpo bruto com o client secret do aplicativo, o mesmo `ME_SECRET`) e publica o corpo na fila `SQS_QUEUE_NAME_RASTREIO`.
- O `EventoRastreioListener` lê a fila e descarta, com log de aviso, corpo inválido ou sem o id do envio. O evento é idempotente pelo registro de eventos externos (origem `MELHOR_ENVIO`, chave envio + evento, porque o webhook não tem id do evento): evento repetido não atualiza o pedido de novo. Falha ao processar marca o evento e devolve a mensagem para a fila entregar de novo; falha só no e-mail ao cliente não.
- Envio que não é de nenhum pedido ou devolução da loja é concluído sem erro.

- As datas de entrega usam o fuso da loja (`America/Sao_Paulo`).

---

## Telas web (Thymeleaf)

- **Público:**
  - `/web/produtos`, a vitrine;
  - barra de pesquisa no cabeçalho de todas as telas: busca por nome ou descrição, com sugestão de títulos durante a digitação (clicar, ou setas e Enter, abre o produto ou, na sugestão "Naruto (série)", a vitrine só com os volumes dela; Enter sem escolher pesquisa o texto), e o botão "Filtros", que abre o menu com autor (com sugestões), gêneros, preço, condição, promoção, estoque e ordenação. É um formulário GET para `/web/produtos`: funciona sem JavaScript (`assets/pesquisa.js` só faz as sugestões e fecha o menu), e a paginação mantém os filtros;
  - `/web/login`;
  - `/web/cadastro`, a criação de conta de cliente. Ao concluir, o cliente recebe um e-mail com o link de confirmação (`/web/cadastro/confirmar?token=...`, válido por 24 horas) e só consegue entrar depois de abri-lo. Cadastro não confirmado em `CADASTRO_PENDENTE_DIAS_EXPIRACAO` dias (padrão `7`) é apagado e o e-mail pode ser cadastrado de novo;
  - `/web/cadastro/confirmacao`, o aviso de link enviado ou inválido, com o formulário para pedir um novo link;
  - `/web/senha/esqueci`, o pedido do link para criar uma senha nova (só cliente; o login tem o atalho "Esqueci minha senha");
  - `/web/senha/redefinir?token=...`, a página do link do e-mail, com a senha nova e a confirmação. Ao salvar, o cliente sai da conta em todos os aparelhos e volta ao login.
- **Cliente** (`/web/conta/**`):
  - carrinho;
  - checkout:
    - novo endereço pelo CEP: a página consulta `GET /web/conta/cep/{cep}`, e rua, bairro, cidade e estado ficam somente leitura (no CEP geral, rua e bairro ficam livres);
    - frete e PIX, boleto ou cartão;
    - cupom de desconto: "Aplicar" mostra a prévia (`GET /web/conta/checkout/simulacao`, sem reservar nada) e o código segue com o pedido, que confere o cupom de novo;
    - o bloco de cartão (salvos e novo) só aparece com "Cartão de crédito", com a imagem da bandeira (`static/assets/bandeiras/`);
  - pagamento: QR Code do PIX, linha digitável do boleto e status do cartão;
  - meus pedidos (o detalhe mostra o cupom e o desconto) e cancelamento;
  - estornos, com o link de dados bancários do boleto;
  - pedido de devolução.
- **Funcionário:**
  - `/web/informacoes-fiscais`, o cadastro dos perfis fiscais (o produto escolhe um perfil no formulário);
  - `/web/cupons`, o cadastro dos cupons (`CUPOM_WRITE`): condições em grupos montadas no formulário (`assets/cupom-regras.js`), datas no horário de Brasília, desativar/reativar;
  - `/web/produtos/desativados`, os produtos desativados, com pesquisa própria e o botão "Reativar";
  - `/web/produtos/estoque/editar`, o estoque em massa (`PRODUTO_WRITE`): tabela com filtros em que só o estoque é editável, por `−`, `+` ou valor digitado; cada mudança é gravada na hora e a linha mostra a última mudança manual (de quanto para quanto, quando e por quem);
  - `/web/produtos/generos/editar`, o cadastro e a troca de nome dos gêneros (`PRODUTO_WRITE`);
  - `/web/produtos/series/editar`, o cadastro e a troca de nome das séries (`PRODUTO_WRITE`);
  - `/web/produtos/novo|editar|excluir`, a gestão de produtos. A imagem é escolhida no formulário e enviada direto ao S3 (`assets/produto-imagem.js`: PNG, JPEG ou WEBP até 5 MB e no mínimo 500 x 500 pixels; salvar fica bloqueado durante o envio);
  - `/web/pedidos`, o painel de envio (o detalhe mostra pagamento, estornos e cancelamento);
  - `/web/devolucoes`, onde o funcionário aprova, recusa, paga o frete de retorno e conclui com estorno.
- **Simulador de eventos** (`APP_SIMULADOR_EVENTOS=true`, só funcionário). Fica no detalhe do pedido e da devolução, e simula, pelo mesmo caminho dos webhooks reais:
  - pagamento confirmado, recebido ou vencido;
  - cartão recusado;
  - estorno concluído ou negado;
  - rastreio postado, entregue ou cancelado.
  
  É útil sem SQS ou webhook local. **Nunca ligue em produção.**

### Login com Google

O botão "Entrar com Google" da tela de login leva a `/oauth2/authorization/google`. O Google devolve o usuário para `/login/oauth2/code/google`.

- **Conta já vinculada ao Google:** entra direto.
- **E-mail novo:** o cliente completa o cadastro em `/web/cadastro/google` (CPF, data de nascimento, sexo, celular e nome de usuário). A conta só é criada nesse momento e não tem senha. O link vale 30 minutos.
- **E-mail de uma conta que já existe:** o cliente confirma a senha da conta em `/web/login/google/vincular`. Só então o Google é vinculado.
- **Recusado:** e-mail não verificado pelo Google e e-mail de funcionário.

Para configurar, crie um cliente OAuth do tipo "Aplicativo da Web" no Google Cloud Console e cadastre o redirect `https://<domínio>/login/oauth2/code/google` de cada ambiente. Depois defina `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` e `GOOGLE_REDIRECT_URI`.

A aplicação não guarda sessão em memória: o pedido de autorização vai num cookie assinado. Por isso funciona com várias instâncias atrás do load balancer.

### Acesso por HTTP fora do `localhost`

Isso vale, por exemplo, para uma VM de teste em `http://<IP>:8080`.

- Defina `AUTH_COOKIE_SECURE=false`. Sem isso, o navegador descarta os cookies de sessão.
- Sem HTTPS, o navegador também não oferece Web Locks. Nesse caso, o `web-auth.js` usa um lease no `localStorage` (que não guarda tokens) para que só uma aba renove a sessão por vez.

Em produção, use sempre HTTPS e `AUTH_COOKIE_SECURE=true`.
