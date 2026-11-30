# Pendências — SysVelox

O que a documentação não responde ou onde ela se contradiz. Cada item diz o que falta para fechar.
Ao resolver, mova para "Resolvidas" com a data, a fonte e a resposta, e atualize os arquivos afetados.

| Id | Pendência | Onde aparece | Como fechar |
|---|---|---|---|
| P-01 | `company_id`: o guia e o `llms.txt` dizem UUID de 36 caracteres; a referência e o OpenAPI dizem "ID da empresa (CNPJ)" | [S-02] passo 4, [S-07] vs [S-03] §1, [S-09] | testar no sandbox com o valor do painel e perguntar ao suporte (chat no painel) |
| P-02 | `items[].icms_uf_dest` (DIFAL) aparece na tabela de campos da referência, mas não no schema `Item` do OpenAPI 1.0.0 | [S-03] §15 vs [S-09] | confirmar com o suporte se o campo existe e o formato. Antes, confirmar na skill tributária se o DIFAL se aplica à loja |
| P-03 | PIX gera `tPag=99` + `xPag="PIX"` e não o código 17, "de propósito" | [S-03] §3 | confirmar com o contador se é aceitável e se a SysVelox permite o código 17 |
| P-04 | Não há tabela completa de rejeições da SEFAZ na documentação | [S-01] | usar a tabela do Manual de Orientação do Contribuinte (Portal da NF-e) via skill tributária |
| P-05 | Comportamento do cancelamento fora do prazo legal (a API só diz "confira o prazo") | [S-01] `CANCELLATION_REJECTED` | testar na homologação ou perguntar ao suporte |
| P-06 | `GET /v1/notas/{id}/eventos` e `/eventos/{evento_id}/xml` aparecem na referência, mas não no OpenAPI 1.0.0 | [S-03] §14 vs [S-09] | confirmar com o suporte e no próximo snapshot do OpenAPI |
| P-07 | Carta de correção (CC-e) aparece na listagem de eventos, mas não há endpoint documentado para emiti-la | [S-03] §14 | perguntar ao suporte |
| P-08 | Devolução de consumidor pessoa física: a loja emite nota de entrada? Qual destinatário, CFOP e indicadores? | [S-03] §13 (exemplo com fornecedor) | contador (skill tributária) + teste na homologação |
| P-09 | Por quanto tempo a SysVelox guarda XML e PDF | não documentado | perguntar ao suporte; enquanto isso, guardar o XML do nosso lado |
| P-10 | Corpo do webhook: `danfe_url_a4` e `cancelled_at` estão no `llms-full.txt`, mas não no schema `WebhookEvento` | [S-08] §7 vs [S-09] | tratar todos os campos como opcionais; confirmar com o suporte |
| P-12 | A API emite NF-e de **entrada** (`tpNF=0`)? O OpenAPI 1.0.0 não tem campo de tipo de operação, e o exemplo de devolução (§13) é de devolução ao fornecedor (saída). Sem isso, não há como emitir pela SysVelox a nota de entrada da devolução feita pelo cliente | [S-03] §13, [S-09] (busca por `tp_nf`, `tipo_operacao`, `entrada`: nada; releitura de [S-03] em 2026-11-21 confirmou) | hipótese **não confirmada**: [S-03] §1 aceita `cfop` começando de 1 a 7, então a API pode derivar `tpNF` do CFOP (1xxx/2xxx = entrada). Fechar emitindo no sandbox (`sk_test_`) uma devolução com CFOP 1202 e conferindo `<tpNF>` no XML, e perguntando ao suporte. Depende também de P-08 |
| P-13 | `destinatario.endereco.codigo_municipio`: o schema `Endereco` não marca nenhum campo como obrigatório, mas a referência diz que é o código IBGE "(não o nome da cidade)" e não informa o que a API faz sem ele (busca pelo nome? deixa a SEFAZ rejeitar?) | [S-03] §2, [S-09] `Endereco` | emitir no sandbox um endereço sem `codigo_municipio` e conferir o `<cMun>` do XML; perguntar ao suporte. Até lá, enviar sempre. **2026-11-29 · DECISÃO DO PROJETO:** o código vem do ViaCEP (`ibge`) e fica em `Cidade.codigoIbge`; cidades gravadas antes podem ir sem ele até um novo endereço ser salvo nelas |
| P-11 | Se e quando enviar `cst_ibs_cbs`/`cclass_trib`/`ibs_cbs` numa empresa do Simples Nacional | [S-03] §8 | skill tributária (`reforma-tributaria.md`) + contador |

## Resolvidas

(nenhuma até 2026-11-21)
