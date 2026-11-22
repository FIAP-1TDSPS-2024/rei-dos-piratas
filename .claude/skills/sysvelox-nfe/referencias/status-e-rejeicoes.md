# Status, erros e rejeições

> Última revisão: 2026-11-21 · Fontes: [S-01] (status e catálogo de erros), [S-07], [S-08], [S-09] (`Documento`, `Error`)
> Natureza: DOCUMENTAÇÃO DA API, salvo indicação.

## Status do documento

| Status | Significado | O que fazer |
|---|---|---|
| `processando` / `processing` | na fila ou sendo transmitido | continuar consultando |
| `authorized` | autorizado; tem `numero`, `serie`, `chave_acesso`, `protocolo` | final: baixar XML e DANFE |
| `contingencia` | SEFAZ da UF fora; NF-e emitida em EPEC, com chave válida e DANFE disponível, mas sem protocolo definitivo | aguardar: a API reconcilia sozinha e vira `authorized` |
| `rejected` | rejeição definitiva da SEFAZ, ou cadastro que impede a emissão (`NO_CERTIFICATE`, `CERTIFICATE_EXPIRED`, `XML_BUILD_ERROR`) | final: corrigir e emitir de novo |
| `error` | falha transitória ou incerta de comunicação. Com `rejeicao.codigo = TRANSMISSION_ERROR` a API tenta de novo sozinha | continuar consultando; se ficar em `error` com outro código, repetir a **mesma** requisição (mesma `Idempotency-Key`), que reprocessa sem duplicar |
| `cancelled` | cancelado depois de autorizado | final |

> Fonte: [S-01] "Consultar o resultado", [S-09] `Documento.status` (enum inclui `contingencia`), [S-03] §14 (contingência) · 2026-11-21

- **Reenvio de NF-e rejeitada:** repetir a mesma requisição reprocessa sem duplicar. Com corpo diferente, use uma
  nova `Idempotency-Key`. [S-01]
- **Polling:** a cada ~2 s; o `llms-full.txt` sugere um limite de ~60 s antes de repetir a requisição. [S-01], [S-08]

## Rejeição da SEFAZ não é erro HTTP

O POST responde 202 e o GET mostra `status: "rejected"` com:

```json
"rejeicao": { "codigo": "539", "motivo": "Duplicidade de NF-e" }
```

O bloco `rejeicao` só existe em `rejected` e `error`. Os códigos numéricos são os da SEFAZ (Manual de Orientação
do Contribuinte da NF-e). Os códigos em texto (`NO_CERTIFICATE`…) são da API. [S-01]

Rejeições já citadas pela SysVelox, a partir de testes reais:

| Situação | Mensagem da SEFAZ | Fonte |
|---|---|---|
| número já usado | 539 "Duplicidade de NF-e" | [S-01], [S-04] |
| `cst_icms` em empresa do Simples | "Informado CST para emissor do Simples Nacional" | [S-03] §5 |
| devolução com pagamento diferente de `sem_pagamento` | "Informado indevidamente campo valor de pagamento" | [S-03] §13 |
| grupo IPI em NFC-e | "NFC-e com grupo do IPI" (a API já evita) | [S-03] §6 |

A tabela completa de rejeições da SEFAZ não está na documentação da SysVelox: **PENDENTE P-04**.

## Formato de erro HTTP

```json
{ "error": { "code": "INVALID_NCM", "message": "O NCM informado é inválido.", "field": "items.0.ncm" } }
```

Leia sempre `error.code` e `error.field`. A resposta nunca expõe stack trace, SQL, senha ou certificado. [S-01]

## Catálogo de códigos (os que afetam NF-e)

| HTTP | `code` | Quando | Ação |
|---|---|---|---|
| 400 | `MISSING_IDEMPOTENCY_KEY` | emissão sem o header | enviar id estável da operação |
| 400 | `INVALID_JSON` | corpo inválido | validar JSON e `Content-Type` |
| 401 | — | chave ausente, inválida ou revogada | conferir `Authorization` |
| 402 | `FRANCHISE_EXCEEDED` | franquia mensal do plano esgotada (produção) | upgrade ou aguardar dia 1º |
| 403 | `FORBIDDEN_ENVIRONMENT` | chave de teste alterando produção | usar `sk_live_` |
| 403 | `LIVE_ONLY` / `DFE_LIVE_ONLY` | consulta só de produção com chave de teste | usar `sk_live_` |
| 404 | `COMPANY_NOT_FOUND` | `company_id` de outra conta | copiar o id certo |
| 404 | `DOCUMENT_NOT_FOUND` | id inexistente ou de outra conta | usar o id da emissão |
| 404 | `XML_NOT_AVAILABLE` / `DANFE_NOT_AVAILABLE` | documento ainda não autorizado | aguardar `authorized` |
| 409 | `IDEMPOTENCY_KEY_REUSED` | mesma chave com corpo diferente | nova chave para nova operação |
| 409 | `DOCUMENT_NOT_CANCELLABLE` | cancelar documento não autorizado | só `authorized` cancela |
| 422 | `MISSING_FIELD`, `INVALID_FIELD` | campo ausente ou inválido (inclui par CST/cClassTrib fora da tabela) | corrigir `error.field` |
| 422 | `INVALID_NCM`, `INVALID_CFOP`, `INVALID_CSOSN`, `INVALID_CST` | código fora do formato | confirmar com o contador |
| 422 | `INVALID_JUSTIFICATION` | justificativa de cancelamento < 15 caracteres | escrever 15+ |
| 422 | `NO_CERTIFICATE` | cancelamento em produção sem certificado | enviar certificado |
| 422 | `CANCELLATION_REJECTED` | SEFAZ rejeitou o cancelamento (motivo em `message`) | conferir prazo e situação |
| 422 | `INVALID_CERTIFICATE`, `INVALID_IMAGE`, `FILE_TOO_LARGE` | certificado ou logo inválido, > 512 KB | conferir arquivo e senha |
| 429 | `RATE_LIMIT_EXCEEDED` | limite por minuto | respeitar `Retry-After` |
| 429 | `TEST_DAILY_LIMIT` | Free: 100 testes no dia | aguardar ou upgrade |
| 429 | `COMPANY_LIMIT_EXCEEDED` | limite mensal da empresa | próximo ciclo |
| 500 | `DANFE_RENDER_ERROR` | falha no PDF | tentar de novo |
| 502 | `CANCELLATION_TRANSMISSION_ERROR` | falha ao comunicar o cancelamento | tentar de novo em instantes |
| 500/502/503 | `INTERNAL_ERROR`… | falha interna ou SEFAZ fora | reenviar com a **mesma** `Idempotency-Key` (não duplica) |

> Fonte: [S-01] "Catálogo de erros e como resolver", [S-08] · 2026-11-21

## Tradução no nosso código (DECISÃO DO PROJETO, a implementar)

Seguindo o AGENTS.md, a `FeignException` crua nunca chega ao serviço: o `ErrorDecoder` do cliente SysVelox traduz
para exceções de `domain/exceptions`. Proposta:

| Da API | Para o domínio |
|---|---|
| 422 de validação (`error.field`) | erro de negócio com o campo (a nota não foi criada; corrigir o cadastro fiscal) |
| 401/403/404 de configuração | `ApiExternaException` (502): problema de configuração, log `ERROR` sem a chave |
| 409 `IDEMPOTENCY_KEY_REUSED` | bug nosso (corpo mudou com a mesma chave): log `ERROR`, nunca trocar a chave automaticamente |
| 429 / 5xx / timeout | sem resposta conclusiva: não gerar nova chave; repetir com a **mesma** chave (é seguro, [S-01]) |
| `rejected` (via GET/webhook) | estado da nota no nosso banco, com código e motivo; ação manual no painel |
