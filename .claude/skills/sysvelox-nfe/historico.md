# Histórico de atualizações — sysvelox-nfe

Registre cada atualização: data, o que mudou, a fonte e quem atualizou. O mais recente fica no topo.

## 2026-11-21 — correção após o primeiro uso

- `consulta-cancelamento-documentos.md`: o título "Devolução de mercadoria (NF-e de entrada)" era uma suposição. A
  documentação só mostra a devolução ao fornecedor (nota de saída). Título corrigido e pendência P-12 aberta (a API
  emite NF-e de entrada?).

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
