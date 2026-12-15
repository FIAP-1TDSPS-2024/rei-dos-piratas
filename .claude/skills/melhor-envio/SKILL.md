---
name: melhor-envio
description: Integração do Rei dos Piratas com a API do Melhor Envio (frete) — inserção de envios no carrinho (POST /api/v2/me/cart) com nota fiscal (options.invoice.key) ou declaração de conteúdo, remoção do carrinho, compra (checkout), geração e impressão de etiquetas, prazos de validade e o mapeamento para o nosso GatewayFrete. Use ao planejar, implementar, testar ou revisar código de frete, envio ou etiqueta, ou ao responder dúvidas sobre a API do Melhor Envio. Para a emissão da NF-e use a skill sysvelox-nfe; para códigos fiscais, tributacao-brasileira.
---

# Melhor Envio — API de frete

Guia da integração com o Melhor Envio. Tudo aqui veio da documentação oficial, com fonte e data de cada
informação. Responda sempre em **português (pt-BR)**.

## Regras de uso desta skill

1. **Nunca invente** campo, rota, prazo ou regra de transportadora. O que não está aqui nem na fonte é
   pendência (`pendencias.md`): diga "não confirmado na documentação".
2. Cada afirmação importante tem etiqueta: `DOCUMENTAÇÃO DA API` (o que o Melhor Envio escreveu),
   `DECISÃO DO PROJETO` ou `PENDENTE`, com a fonte (`[M-xx]`, ver `fontes.md`) e a data da consulta.
3. **Segurança do projeto prevalece** (AGENTS.md): token OAuth, client secret e segredo do webhook só em
   variáveis de ambiente; testes nunca chamam a API real (WireMock).
4. Documentação mudou? Atualize o arquivo afetado com a nova data e registre em `historico.md`.

## Fluxo resumido (como usamos)

1. Cotação no checkout: `POST /api/v2/me/shipment/calculate` (valor e prazo do frete do pedido).
2. Nota fiscal de venda **autorizada** (SysVelox) → só então o envio entra no carrinho:
   `POST /api/v2/me/cart` com `options.invoice.key` (envio comercial). O item do carrinho **não pode ser alterado**.
3. Compra: `POST /api/v2/me/shipment/checkout` com os ids (saldo da carteira).
4. Etiquetas: `POST /api/v2/me/shipment/generate` e impressão (`/print`).
5. Rastreio por webhook: Lambda valida o HMAC (`x-me-signature`) e publica na fila `SQS_QUEUE_NAME_RASTREIO`,
   consumida pelo `EventoRastreioListener`.

## Índice

| Arquivo | Conteúdo |
|---|---|
| `referencias/carrinho-compra-etiquetas.md` | carrinho (campos, nota fiscal x declaração de conteúdo, resposta), remoção, compra, geração de etiquetas, prazos |
| `referencias/mapeamento-rei-dos-piratas.md` | como o nosso domínio vira o payload e em que momento do pedido cada chamada acontece |
| `fontes.md` | fontes (M-xx) com link e data |
| `pendencias.md` | o que a documentação não responde |
| `historico.md` | mudanças desta skill |
