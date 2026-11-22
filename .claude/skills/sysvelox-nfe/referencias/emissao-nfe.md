# Emissão de NF-e — `POST /v1/nfe`

> Última revisão: 2026-11-21 · Fonte principal: [S-03] (referência de campos) e [S-09] (OpenAPI 1.0.0,
> schemas `EmitirNfDocumento`, `Item`, `Endereco`, `ValorAliquota`) · Revisar quando: o OpenAPI mudar.
> Natureza de tudo neste arquivo: DOCUMENTAÇÃO DA API, salvo indicação.

`POST /v1/nfe` (modelo 55) e `POST /v1/nfce` (modelo 65) usam **o mesmo formato de payload**; mudam a URL e a
numeração/série. [S-03] §introdução

## Cabeçalhos

| Header | Obrigatório | Regra |
|---|---|---|
| `Authorization` | sim | `Bearer sk_test_…` ou `sk_live_…` |
| `Idempotency-Key` | sim (sem ele: `400 MISSING_IDEMPOTENCY_KEY`) | até 190 caracteres [S-09]; única por (conta, CNPJ, chave). Mesma chave + mesmo corpo devolve a operação original; mesma chave + corpo diferente = `409 IDEMPOTENCY_KEY_REUSED` [S-01] |
| `Content-Type` | sim | `application/json` (corpo inválido: `400 INVALID_JSON`) |

Resposta: `202 {"id": "nf_…", "tipo": "nfe", "status": "processando"}` (schema `Accepted`). [S-01], [S-09]

## Valores monetários

Sempre **inteiros em centavos**. R$ 12,90 = `1290`, nunca `12.90`. [S-03] §1, [S-07]

## Raiz do payload

| Campo | Tipo | Obrigatório | Regra |
|---|---|---|---|
| `company_id` | string | sim | ver **P-01**: UUID [S-02] ou CNPJ [S-03]/[S-09] |
| `items` | lista | sim | não pode ser vazia |
| `payment_method` | string (enum) | não, padrão `dinheiro` | `dinheiro`, `cheque`, `cartao_credito`, `cartao_debito`, `credito_loja`, `vale_alimentacao`, `vale_refeicao`, `vale_presente`, `vale_combustivel`, `boleto`, `deposito_bancario`, `pix`, `transferencia`, `sem_pagamento`, `outros` |
| `payments` | lista `{method, amount_cents}` | não | pagamento dividido; substitui `payment_method` (um `<detPag>` por entrada) |
| `change_cents` | int ≥ 0 | não | troco (`vTroco`), omitido se 0 |
| `discount_cents` | int ≥ 0 | não | desconto total, rateado entre os itens pelo valor bruto (item com `discount_cents` próprio usa o dele) |
| `freight_cents` | int ≥ 0 | não | frete; soma no `vNF` |
| `insurance_cents`, `other_expenses_cents` | int ≥ 0 | não | seguro; outras despesas |
| `destinatario` | objeto | não (recomendado na NF-e) | ver abaixo |
| `entrega` | objeto | não | entrega em endereço diferente do destinatário (mesma forma de `retirada`) |
| `modalidade_frete` | int | não, padrão 9 | 0 emitente, 1 destinatário, 2 terceiros, 3 próprio emitente, 4 próprio destinatário, 9 sem transporte. Com `transportadora` e sem `modalidade_frete`, assume 0. `transportadora` com 9 é inconsistente e a SEFAZ pode rejeitar |
| `transportadora` | objeto | não | `documento`, `nome`, `inscricao_estadual`, `endereco` (texto), `municipio_nome`, `uf` |
| `veiculo_transporte` | objeto | não | `placa`, `uf`, `rntc` |
| `volumes` | objeto | não | `quantidade`, `especie`, `marca`, `numeracao`, `peso_liquido_kg`, `peso_bruto_kg` |
| `duplicatas` | lista | não (só NF-e) | `{numero, vencimento (AAAA-MM-DD), valor_cents > 0}`; grupo informativo `cobr`, não muda o `detPag` |
| `fatura` | objeto | não | `numero` (padrão "1"), `valor_original_cents`, `valor_desconto_cents`, `valor_liquido_cents`; montada das duplicatas se omitida |
| `informacoes_complementares` | texto ≤ 5000 | não | `infCpl` (pedido, observações) |
| `informacoes_fisco` | texto ≤ 2000 | não | `infAdFisco`, raramente necessário |
| `retirada` | objeto | não (NF-e) | endereço de retirada diferente do emitente |
| `autorizados_download_xml` | lista ≤ 10 | não | CPF/CNPJ autorizados a baixar o XML na SEFAZ (ex.: contador) |
| `intermediador` | objeto | não | `{cnpj, identificador_cadastro}` da plataforma (marketplace); liga `indIntermed=1` (NT 2020.006) |
| `documento_referenciado` | string 44 dígitos | obrigatório se `finalidade=4` | chave da nota original |
| `documentos_referenciados` | lista | não | várias chaves; soma-se a `documento_referenciado` |
| `finalidade` | int 1–4 | não, padrão 1 | 1 normal, 2 complementar, 3 ajuste, 4 devolução |
| `nat_op` | string | não | padrão "Venda de mercadoria"; com `finalidade=4`, "Devolucao de mercadoria" |
| `ind_final` | int 0/1 | não, padrão 1 | consumidor final (0 é o padrão em devolução) |
| `ind_pres` | int 0–9 | não, padrão 1 [S-09] | indicador de presença |

- **Subcampos de `volumes`, `transportadora`, `veiculo_transporte` e `fatura`:** no OpenAPI 1.0.0 esses quatro são
  `object` sem propriedades declaradas. Os subcampos da tabela acima vêm da referência [S-03] §9 e §10. Conferido em
  2026-11-21 com o snapshot do OpenAPI.
- **Operação interna ou interestadual (`idDest`):** a API calcula sozinha, comparando a UF da empresa com a do
  endereço do destinatário. [S-03] §2 e §13
- **Pagamento PIX:** `pix` gera `tPag=99` ("Outros") + `xPag="PIX"`, e não o código 17. Segundo a SysVelox, é
  de propósito. [S-03] §3 · ver **P-03**
- **Cartão:** cartão de crédito ou débito sempre leva `tpIntegra=2` + `tBand=99` no XML. [S-03] §3

### `destinatario`

| Campo | Regra |
|---|---|
| `documento` | CPF (11) ou CNPJ (14), só números; obrigatório dentro do objeto |
| `nome` | se vazio, usa "CONSUMIDOR" |
| `inscricao_estadual` | com CNPJ, gera `indIEDest=1`; `"ISENTO"` gera `indIEDest=2` |
| `endereco` | `logradouro`, `numero`, `complemento`, `bairro`, `codigo_municipio` (IBGE, 7 dígitos), `municipio_nome`, `uf`, `cep` |

Sem endereço a nota sai válida, mas o DANFE da NF-e fica sem o canhoto completo. [S-03] §2

## Item (`items[]`)

Obrigatórios [S-09]: `description`, `ncm`, `cfop`, `unit`, `quantity`, `unit_price_cents`, `cst_pis`, `cst_cofins`,
e **um** de `csosn` (Simples Nacional, CRT 1) ou `cst_icms` (Regime Normal, CRT 3), **nunca os dois**.

| Campo | Formato [S-09] | Regra |
|---|---|---|
| `description` | string | texto livre |
| `ncm` | `^\d{8}$` | — |
| `cfop` | `^[1-7]\d{3}$` | — |
| `unit` | até 6 | UN, KG, CX… |
| `quantity` | number | aceita decimal |
| `unit_price_cents` | int ≥ 0 | o total do item (`unit_price_cents × quantity`) é calculado pela API; ver NT 2026.008 em `reforma-tributaria-na-api.md` |
| `discount_cents` | int ≥ 0 | desconto do item |
| `origem_mercadoria` | int 0–8, padrão 0 | segundo [S-03], só afeta o imposto aproximado |
| `cest` | `^\d{7}$` ou null | na prática obrigatório para alguns CSOSN de ST (ex.: 500) |
| `csosn` | `^\d{3}$` | Simples Nacional |
| `cst_icms` + `icms` | `^\d{2,3}$` + `{base_cents, aliquota, valor_cents}` | só Regime Normal. Para empresa CRT 1, a SEFAZ rejeita qualquer `cst_icms` ("Informado CST para emissor do Simples Nacional") |
| `cst_pis` / `cst_cofins` | `^\d{2}$` | sempre obrigatórios |
| `pis` / `cofins` | `{base_cents, aliquota, valor_cents}` | sem eles, os valores saem zerados; a API não recalcula |
| `ipi` | `{cst, enquadramento, base_cents, aliquota, valor_cents}` | só NF-e; sem ele sai CST 53 zerado |
| `ipi_devol` | `{valor_cents, percentual_devolvido}` | devolução com IPI destacado na compra |
| `cst_ibs_cbs`, `cclass_trib`, `ibs_cbs` | 3 dígitos, 6 dígitos, objeto | os três juntos; ver `reforma-tributaria-na-api.md` |
| `icms_uf_dest` | objeto | DIFAL. Aparece só em [S-03] §15, **não no OpenAPI**: ver **P-02** |

> "A API não decide CST/CSOSN/CFOP por você — ela só monta o XML e valida o formato." [S-03] §1.
> A escolha dos códigos é da skill `tributacao-brasileira` e do contador.

## Erros de validação na emissão

`422 MISSING_FIELD` / `INVALID_FIELD` / `INVALID_NCM` / `INVALID_CFOP` / `INVALID_CSOSN` / `INVALID_CST`, com
`error.field` apontando o campo (ex.: `items.0.ncm`). Lista completa em `status-e-rejeicoes.md`. [S-01]
