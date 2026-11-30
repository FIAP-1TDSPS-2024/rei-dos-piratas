# Mapeamento: domínio do Rei dos Piratas → payload da SysVelox

> Última revisão: 2026-11-21 · Natureza: DECISÃO DO PROJETO (proposta para a implementação), apoiada nos campos
> documentados (ver `emissao-nfe.md`). Nada aqui foi implementado ainda.
> Revisar quando: mudar o domínio (`Pedido`, `InformacaoFiscal`, `Endereco`, `Pagamento`) ou o OpenAPI.

## Arquitetura (padrão do AGENTS.md)

- **Porta** `domain/gateway/GatewayNotaFiscal` com tipos de domínio, por exemplo `emitir(SolicitacaoNotaFiscal)`,
  `consultar(idDocumento)`, `cancelar(idDocumento, justificativa)` e `baixarXml(idDocumento)`.
- **Adaptador** em `infrastructure/external_interface/feign/sysvelox/` (cliente Feign + DTOs em `dto/`):
  - `ErrorDecoder` próprio, que traduz os erros como em `status-e-rejeicoes.md`;
  - configuração do cliente **sem** `@Configuration`, para o interceptor do token não vazar para outros clientes.
- **Contrato** testado com WireMock (como o `GatewayPagamentoAsaasTest`), usando os exemplos de `exemplos.md`.
- **Agregado:** `NotaFiscal` como filha de `Pedido` (1–1 na venda; devoluções podem gerar notas de entrada), com
  id da SysVelox, status, número, série, chave de acesso, protocolo, código/motivo de rejeição e chave do XML guardado.
  Migration nova; nunca editar as existentes.
- **Webhook:** endpoint com HMAC, idempotência e tradução para evento de domínio (ver `webhooks.md`).
- **Sem dinheiro movido:** a emissão não move dinheiro, mas segue a mesma ideia do Asaas. Gravar a intenção (T1),
  chamar a API fora da transação e gravar o resultado (T2) sem rebaixar status.

## Quando emitir

Depois do `PAYMENT_CONFIRMED` (pagamento confirmado) e **antes** de comprar a etiqueta: a etiqueta do Melhor Envio
usa a chave da nota (o adaptador de frete já tem um `InvoiceDto`, e o `Pedido` tem o campo `notaFiscal`).
> DECISÃO DO PROJETO (adotada em 2026-11-30): o envio só entra no carrinho do Melhor Envio no `organizarPedidosParaEnvio`, com a nota autorizada (skill `melhor-envio`).

## Campo a campo

| Payload SysVelox | De onde vem | Observação |
|---|---|---|
| header `Idempotency-Key` | `nfe-pedido-{pedido.id}` (devolução: `nfe-devolucao-{devolucao.id}`) | estável: um retry nunca gera duas notas |
| `company_id` | variável `SYSVELOX_COMPANY_ID` | ver **P-01** (UUID ou CNPJ) |
| `destinatario.documento` | `Cliente.cpf` | só números |
| `destinatario.nome` | `Usuario.nomeCompleto` | — |
| `destinatario.endereco.*` | `Pedido.enderecoEntrega` (`Endereco` + `Cidade` + `Estado`) | **lacuna:** `codigo_municipio` (IBGE, 7 dígitos) não é guardado hoje. O ViaCEP devolve `ibge`: falta guardar (migration) |
| `items[].description` | `Produto.nome` | — |
| `items[].quantity` | quantidade do `ItemProdutoPedido` | — |
| `items[].unit_price_cents` | `ItemProdutoPedido.precoUnitario` × 100 | `BigDecimal` com escala 2 → `longValueExact()`; nunca `double` |
| `items[].ncm` | `InformacaoFiscal.ncm.codigo()` | 8 dígitos com zeros à esquerda |
| `items[].origem_mercadoria` | `InformacaoFiscal.origem.id()` | — |
| `items[].cfop` | `cfopEstadual` se a UF do destino for a da loja (`DadosEmpresa.stateAbbr`); senão `cfopInterestadual` | a API calcula o `idDest` sozinha; o CFOP é nosso |
| `items[].csosn` | `InformacaoFiscal.csosn.codigo()` | empresa CRT 1: **nunca** mandar `cst_icms` |
| `items[].cst_pis` / `cst_cofins` | `cstPis.codigo()` / `cstCofins.codigo()` | sem objetos `pis`/`cofins` (valores zerados no Simples) |
| `items[].unit` | `InformacaoFiscal.unidade.sigla()` | — |
| `items[].cest` | `InformacaoFiscal.cest` (se houver) | — |
| `freight_cents` | `Pedido.valorFrete` × 100 | — |
| `modalidade_frete`, `transportadora`, `volumes` | frete do Melhor Envio (`servicoEntrega`, volumes do pedido) | modalidade 0 = por conta do emitente: **confirmar com o contador** |
| `payment_method` | `Pagamento.tipo`: `PIX`→`pix`, `BOLETO`→`boleto`, `CREDIT_CARD`→`cartao_credito` | sobre o `tPag` do PIX, ver **P-03** |
| `informacoes_complementares` | "Pedido {id}" + texto exigido para o Simples (ver skill tributária) | ≤ 5000 caracteres |
| `ind_final` / `ind_pres` | 1 / presença "internet" | o valor de `ind_pres` para venda pela internet vem do MOC da NF-e (skill tributária) |
| `autorizados_download_xml` | CNPJ/CPF do contador (configuração) | opcional |
| `intermediador` | não enviar nas vendas do site próprio | só em venda por marketplace |
| `cst_ibs_cbs` / `cclass_trib` / `ibs_cbs` | não enviar por enquanto | ver **P-11** |

## Depois da resposta

- `authorized` (webhook ou GET): gravar número, série, chave, protocolo e o XML no nosso armazenamento. Liberar a
  compra da etiqueta.
- `rejected`: gravar código e motivo; aviso ao funcionário no painel; corrigir o cadastro fiscal e reemitir.
- **Cancelamento do pedido** com nota autorizada: `POST /cancelamento` dentro do prazo legal. Fora do prazo, a
  saída é outra (ver skill tributária), não um cancelamento.
- **Devolução concluída (cliente devolve à loja):** só implementar depois de fechar **P-08** (o contador confirma que
  a loja emite nota de entrada e com que dados) e **P-12** (a SysVelox emite nota de entrada). O exemplo `finalidade: 4`
  da documentação é de devolução ao fornecedor, não serve para esse caso sem confirmação.
