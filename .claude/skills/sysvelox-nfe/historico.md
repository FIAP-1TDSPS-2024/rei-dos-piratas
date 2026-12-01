# Histórico de atualizações — sysvelox-nfe

Registre cada atualização: data, o que mudou, a fonte e quem atualizou. O mais recente fica no topo.

## 2026-11-21 — correção após o primeiro uso

- `consulta-cancelamento-documentos.md`: o título "Devolução de mercadoria (NF-e de entrada)" era uma suposição. A
  documentação só mostra a devolução ao fornecedor (nota de saída). Título corrigido e pendência P-12 aberta (a API
  emite NF-e de entrada?).
- Releitura de [S-03] §13: confirmado que não há campo de tipo de operação; anotada em P-12 a hipótese de a API
  derivar `tpNF` do CFOP (§1 aceita CFOP de 1 a 7) e o teste no sandbox que fecha a dúvida. Registrado também
  `documentos_referenciados` (lista, aditivo a `documento_referenciado`).
- Revisão do `NfeAppClient`: aberta a P-13 (`codigo_municipio` opcional no schema, efeito da ausência não documentado).

## 2026-11-21 — criação

- Skill criada a partir da documentação oficial consultada em 2026-11-21 ([S-01] a [S-10]).
- Snapshot do OpenAPI 3.1.0, versão `1.0.0`, salvo em `referencias/snapshots/openapi-2026-11-21.json`.
- 11 pendências abertas (P-01 a P-11), entre elas três divergências entre a documentação e o OpenAPI (P-02, P-06, P-10).

## Como atualizar

1. Baixe o `openapi.json` atual para `referencias/snapshots/openapi-<data>.json` (mantenha o anterior).
2. Compare os dois: endpoints, campos, enums e `required`. Ajuste `emissao-nfe.md` e os demais arquivos afetados.
3. Releia [S-01], [S-03] e [S-08] e atualize as datas em `fontes.md`.
4. Revise as pendências: alguma foi resolvida pela nova versão?
5. Registre aqui o que mudou.

## 2026-11-29 — emissão da nota de venda ligada ao pedido

- `mapeamento-rei-dos-piratas.md` continua valendo; no código, a solicitação é montada por `SolicitacaoNotaFiscal.venda` e enviada pelo `EmissaoNotaFiscalService` depois da confirmação do pagamento.
- P-13: o código IBGE passou a ser guardado (vem do ViaCEP).
- `modalidade_frete` e `ind_pres` ficaram configuráveis (`NFE_MODALIDADE_FRETE`, `NFE_INDICADOR_PRESENCA`), sem valor padrão, até a decisão do contador. Os padrões da API (9 e 1) não servem para a venda pela internet.

## 2026-11-30 — consulta, guarda do XML, cancelamento e DANFE

- Guarda do XML adotada: bucket S3 próprio (`S3_BUCKET_NAME_NOTAS_FISCAIS`), chave `notas-fiscais/<ano>/<chave de acesso>.xml`. O DANFE não é guardado: é buscado na API quando pedido.
- XML do evento de cancelamento continua fora (rotas de eventos fora do OpenAPI, P-06).

## 2026-11-30 — envio com a chave da nota

- Decisão "emitir antes de comprar a etiqueta" adotada: o envio no Melhor Envio só é criado no `organizarPedidosParaEnvio`, com a NF-e autorizada (skill `melhor-envio`).

## 2026-11-30 — cancelamento automático

- Cancelamento do pedido não enviado cancela a NF-e autorizada (cláusula décima segunda do Ajuste SINIEF 07/2005: até 24 h e sem circulação). Fora do prazo continua pendente (P-04, P-12 da skill tributária).

## 2026-11-30 — segredo do webhook

- Corrigido `webhooks.md`: o segredo `whsec_…` não é informado no cadastro; a SysVelox o gera e exibe uma única vez, ao criar o webhook (confirmado no painel).

## 2026-11-30 — eventos do webhook processados

- Recepção via Lambda + SQS registrada em `webhooks.md`; consumidor implementado (`EventoNfeListener`, `TradutorEventoSysvelox`, `RastreioNfeService`). As datas do corpo (`authorized_at`, `cancelled_at`) são ignoradas: formato não documentado (P-10).
