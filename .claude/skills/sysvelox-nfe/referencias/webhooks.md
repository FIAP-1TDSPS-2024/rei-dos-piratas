# Webhooks

> Última revisão: 2026-11-21 · Fontes: [S-01] Webhooks, [S-07], [S-08] §7, [S-09] (`webhooks.documentoAtualizado`, schema `WebhookEvento`)
> Natureza: DOCUMENTAÇÃO DA API, salvo indicação.

## Cadastro

- Uma pessoa cadastra só a **URL** em **Minha conta → Webhooks**, no painel; não há campo para o segredo.
  O segredo (`whsec_…`) é **gerado pela SysVelox e exibido uma única vez, ao criar o webhook**: copie na hora
  para o cofre (Secrets Manager/SSM). Perdeu? Não dá para consultar de novo: é preciso criar outro webhook.
  > Fonte: verificação no painel pelo dono do produto · 2026-11-30 · CONFIRMADO NO PAINEL
  O OpenAPI não tem endpoint para cadastrar webhook. [S-07], [S-08], [S-09]

## Eventos de NF-e

`nfe.authorized`, `nfe.rejected`, `nfe.cancelled`. Os de NFC-e são equivalentes (`nfce.*`); NFS-e não envia
webhook. [S-01], [S-08]

## Corpo

| Evento | Campos | Fonte |
|---|---|---|
| `authorized` | `event`, `document_id`, `company_id`, `number`, `series`, `access_key`, `protocol`, `authorized_at`, `danfe_url`, `danfe_url_a4` | [S-08] §7 |
| `rejected` | os campos comuns + `reject_code`, `reject_reason` | [S-08] §7, [S-09] |
| `cancelled` | os campos comuns + `access_key`, `protocol`, `cancelled_at` | [S-08] §7 |

> O schema `WebhookEvento` do OpenAPI lista `event`, `document_id`, `company_id`, `number`, `series`,
> `access_key`, `protocol`, `authorized_at`, `danfe_url`, `reject_code`, `reject_reason`, **sem** `danfe_url_a4`
> e `cancelled_at`. Trate todos os campos como opcionais. **PENDENTE P-10**

## Assinatura (obrigatória verificar)

Headers de cada entrega:

```
X-ApiNotas-Signature: t=1700000000,v1=<hmac-sha256 hex>
X-ApiNotas-Event: nfe.authorized
```

Verificação, segundo [S-01] e [S-08]:
1. Extrair `t` e `v1` do header.
2. Rejeitar se `|agora − t| > 300 s` (proteção contra replay).
3. Calcular `HMAC-SHA256(chave = whsec_…, mensagem = "{t}.{corpo bruto}")` em hex, usando o **corpo bruto**, sem
   re-serializar o JSON.
4. Comparar com `v1` **em tempo constante**.

## Entrega e retentativas

- Qualquer resposta fora de 2xx gera nova tentativa: 30 s, 1, 2, 4, 8, 16 e 32 min, até 8 tentativas.
- Redirecionamentos HTTP nunca são seguidos.
  > Fonte: [S-01], [S-09] · 2026-11-21

## Recepção: Lambda + SQS (DECISÃO DO PROJETO, implementada em 2026-11-30)

O webhook não entra pela aplicação: uma Lambda (API Gateway, fora deste repositório) valida a assinatura (janela
de 300 s, HMAC sobre `"{t}.{corpo bruto}"`, tempo constante), descarta com 200 o que não processamos e publica o
corpo bruto na fila `SQS_QUEUE_NAME_NFE`. Na aplicação: `EventoNfeListener` → `TradutorEventoSysvelox` →
`RastreioNfeService` (idempotência pelo `EventoExterno`, chave documento + evento) → `NotaFiscalService.processarEvento`.
Por isso não há rota pública nem `HmacUtil` na aplicação para este webhook; as demais regras abaixo valem.

## Como implementar no nosso projeto (DECISÃO DO PROJETO, padrão já usado no Melhor Envio)

Segue o padrão do `WebhookRastreioMelhorEnvio`, exigido pelo AGENTS.md:
- **Assinatura:** validar com o `HmacUtil` e `MessageDigest.isEqual` (nunca `equals`). Assinatura ausente,
  inválida ou fora da janela responde **401** via `AssinaturaInvalidaException`.
- **Corpo:** não logar o corpo; logar só o evento, o `document_id` e o resultado.
- **Tradução:** traduzir o corpo para um evento de domínio (ex.: `EventoNotaFiscal`). O que não der para processar
  (evento desconhecido, documento que não é nosso) é **descartado** com `WARN` e resposta 2xx, sem exceção.
- **Idempotência e ordem:** o mesmo evento pode chegar até 8 vezes e fora de ordem. Usar `EventoExterno` com lease,
  como nos eventos do Asaas. Nunca rebaixar status (ex.: `authorized` depois de `cancelled` não volta a autorizada).
- **Falha de processamento sobe** (não engolir com `catch (Exception)`), para a SysVelox tentar de novo.
- **Polling como plano B:** se o webhook não chegar, consultar `GET /v1/notas/{id}`.
- **Rota pública** só para o endpoint do webhook, como já é o `/rastreio/webhook` (mudança no `SecurityConfig`
  exige aprovação explícita e teste no `PermissoesIntegrationTest`).
