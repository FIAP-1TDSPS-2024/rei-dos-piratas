# Exemplos de requisição e resposta

> Última revisão: 2026-11-21 · Natureza: DOCUMENTAÇÃO DA API (cada exemplo indica a página de origem).
> Use estes exemplos como base dos stubs WireMock dos testes de contrato. Os ids e chaves são fictícios.

## Resposta da emissão (202)

Origem: [S-01] "Exemplo — emitir uma NFC-e" e [S-09] `Accepted` (a NF-e responde no mesmo formato, com `"tipo": "nfe"`).

```json
{ "id": "nf_xxxxxxxxx", "tipo": "nfe", "status": "processando" }
```

## Documento autorizado — `GET /v1/notas/{id}`

Origem: [S-01] "Resposta de uma nota autorizada"; campos extras de [S-09] `Documento`.

```json
{
  "id": "nf_xxxxxxxxx",
  "tipo": "nfe",
  "status": "authorized",
  "numero": 123,
  "serie": 1,
  "chave_acesso": "35260...(44 dígitos)",
  "protocolo": "135260000000000"
}
```

No sandbox, a resposta traz também `"simulado": true` e o protocolo começa com `999`. [S-01]

## Documento rejeitado

Origem: [S-01] "Resposta de uma nota rejeitada".

```json
{
  "id": "nf_xxxxxxxxx",
  "tipo": "nfe",
  "status": "rejected",
  "numero": null,
  "serie": null,
  "chave_acesso": null,
  "protocolo": null,
  "rejeicao": { "codigo": "539", "motivo": "Duplicidade de NF-e" }
}
```

## Erro de validação (422)

Origem: [S-01] "Erros".

```json
{ "error": { "code": "INVALID_NCM", "message": "O NCM informado é inválido.", "field": "items.0.ncm" } }
```

## NF-e com destinatário completo, frete e pagamento

Montado **só com campos documentados** em [S-03] §2, §3, §4, §9 e §11 (a SysVelox não publica um exemplo
completo de NF-e B2C; este junta os trechos documentados). Os códigos fiscais são ilustrativos: o que usar vem
da skill `tributacao-brasileira`.

```http
POST /v1/nfe
Authorization: Bearer sk_test_xxxxxxxxxxxxxxxx
Idempotency-Key: nfe-pedido-1234
Content-Type: application/json
```

```json
{
  "company_id": "123e4567-e89b-12d3-a456-426614174000",
  "destinatario": {
    "documento": "11122233396",
    "nome": "Cliente Exemplo",
    "endereco": {
      "logradouro": "Rua Exemplo", "numero": "100", "complemento": null, "bairro": "Centro",
      "codigo_municipio": "3550308", "municipio_nome": "São Paulo", "uf": "SP", "cep": "01001000"
    }
  },
  "items": [
    {
      "description": "Produto exemplo", "ncm": "12345678", "cfop": "5102", "unit": "UN",
      "quantity": 2, "unit_price_cents": 4590, "origem_mercadoria": 0,
      "csosn": "102", "cst_pis": "07", "cst_cofins": "07"
    }
  ],
  "freight_cents": 2120,
  "modalidade_frete": 0,
  "volumes": { "quantidade": 1, "especie": "Caixa", "peso_bruto_kg": 0.4 },
  "payment_method": "pix",
  "informacoes_complementares": "Pedido 1234"
}
```

## Cancelamento

Origem: [S-03] §14, [S-09].

```http
POST /v1/notas/{id}/cancelamento
Content-Type: application/json

{ "justificativa": "Erro de digitação no valor total da venda" }
```

## Webhook `nfe.authorized`

Origem: [S-01] "Webhooks" (corpo de exemplo com `nfce.authorized`; para NF-e o evento é `nfe.authorized`) e [S-08] §7.

```http
X-ApiNotas-Signature: t=1700000000,v1=<hmac-sha256 hex>
X-ApiNotas-Event: nfe.authorized
```

```json
{
  "event": "nfe.authorized",
  "document_id": "nf_xxxxx",
  "company_id": "123e4567-e89b-12d3-a456-426614174000",
  "number": 123,
  "series": 1,
  "access_key": "...",
  "protocol": "...",
  "authorized_at": "..."
}
```

## Verificação da assinatura

Origem: [S-05] "Verificando a assinatura do webhook" (exemplos oficiais em PHP e Node.js). A regra é:
`hash_hmac('sha256', "{timestamp}.{corpoBruto}", segredo)`, comparação em tempo constante e tolerância de 300 s.
No nosso projeto, a verificação fica na Lambda que publica na fila (ver `webhooks.md`).

## Modelos completos de código

A página [S-05] tem modelos prontos para baixar, inclusive em Java (`java.net.http.HttpClient`, JDK 11+), com
emissão, polling e download de XML e PDF. Não estão copiados aqui; consulte o link quando precisar.
