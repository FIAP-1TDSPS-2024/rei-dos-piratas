# Mapeamento — Rei dos Piratas

> Última revisão: 2026-11-30 · Natureza: DECISÃO DO PROJETO, salvo indicação.

## Onde fica no código

- Porta `domain/gateway/GatewayFrete`; adaptador `infrastructure/external_interface/feign/melhorenvio/GatewayFreteMelhorEnvio`
  (cliente `FreteAppClient`, token OAuth no `ProvedorTokenMelhorEnvio`, config própria sem `@Configuration`).
- Webhook de rastreio: uma Lambda (fora deste repositório) valida o `x-me-signature` (Base64 do HMAC-SHA256 do
  corpo bruto com o client secret do app) e publica o corpo na fila `SQS_QUEUE_NAME_RASTREIO`. Na aplicação:
  `messaging/EventoRastreioListener` → `melhorenvio/TradutorEventoRastreio` → `RastreioService` (idempotência pelo
  `EventoExterno`, origem `MELHOR_ENVIO`, chave envio + evento). Não há rota pública de webhook.

## Quando cada chamada acontece

| Momento do pedido | Chamada | Observação |
|---|---|---|
| Checkout (cliente) | cotação (`calculate`) | define `valorFrete` e `servicoEntrega` do pedido |
| Pagamento confirmado | nenhuma | o pedido vai a `PREPARANDO_ENVIO` e a NF-e de venda é solicitada |
| Funcionário organiza o envio | `cart` (se o pedido ainda não tem envio) + `checkout` | exige NF-e de venda **autorizada**: a chave vai em `options.invoice.key` [M-01]; o item não pode ser alterado depois [M-03] |
| Funcionário gera e imprime | `generate` + `print` | |
| Devolução | `cart/reverse` | usa o envio original |

**Por que o envio só entra no carrinho no "organizar":** envio comercial exige a chave da NF-e, que só existe
depois da autorização, e o item do carrinho não pode ser alterado. Criar o envio no pagamento (como era até
2026-11-30) deixava o envio sem nota. Efeito colateral: cancelar um pedido em `PREPARANDO_ENVIO` não deixa
envio órfão no carrinho.

## Campo a campo (`POST /cart`)

| Campo | De onde vem |
|---|---|
| `service` | `Pedido.servicoEntrega` (escolhido no checkout) |
| `from` | `DadosEmpresa` + endereço da loja (`company_document` = CNPJ, `state_register` = IE) |
| `to` | cliente (`document` = CPF) + `Pedido.enderecoEntrega` |
| `products` | itens do pedido (nome, quantidade, preço unitário) |
| `volumes` | `Volume.para(itens)` (um volume) |
| `options.insurance_value` | `Pedido.valorTotal` |
| `options.non_commercial` | sempre `false` (a loja é contribuinte do ICMS [M-03]) |
| `options.invoice.key` | `NotaFiscal.chaveAcesso` da nota de venda autorizada |
| `options.platform` / `reminder` | "Rei dos Piratas" / "Entrega do pedido {id}" |
