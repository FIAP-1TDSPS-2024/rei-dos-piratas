# Consulta, cancelamento, devolução e guarda dos documentos

> Última revisão: 2026-11-21 · Fontes: [S-01], [S-03] §13–14, [S-04] §2, [S-08], [S-09]
> Natureza: DOCUMENTAÇÃO DA API, salvo indicação.

## Consulta

| Rota | Retorno |
|---|---|
| `GET /v1/notas/{id}` | schema `Documento`: `id`, `tipo`, `status`, `numero`, `serie`, `chave_acesso`, `protocolo`, `simulado`, `contingencia`, `danfe_url`, `danfe_url_a4`, `rejeicao` [S-09] |
| `GET /v1/notas/{id}/xml` | XML autorizado (`404 XML_NOT_AVAILABLE` antes de `authorized`) |
| `GET /v1/notas/{id}/danfe?tipo=a4` (ou `termica`) | PDF do DANFE (`404 DANFE_NOT_AVAILABLE` antes de `authorized`) |
| `GET /v1/notas?cnpj=&id=&status=&de=&ate=&q=&limite=` | lista da conta, mais recentes primeiro, limitada ao ambiente da chave; `limite` de 1 a 100 [S-04] §2 |

`danfe_url` fica disponível a partir de `authorized` ou `contingencia` e exige `Authorization`. [S-09]

## Cancelamento

- `POST /v1/notas/{id}/cancelamento` com `{"justificativa": "…"}`. O mínimo de 15 caracteres é exigência da SEFAZ.
- É **síncrono**: a resposta já traz o resultado (`200`, `401`, `404`, `422` no OpenAPI).
- Só funciona em `authorized`; caso contrário, `409 DOCUMENT_NOT_CANCELLABLE`.
- Rejeição da SEFAZ ao cancelar: `422 CANCELLATION_REJECTED`, com o motivo em `error.message`. Falha de comunicação: `502 CANCELLATION_TRANSMISSION_ERROR`.
  > Fonte: [S-03] §14, [S-01] catálogo, [S-09] `/v1/notas/{id}/cancelamento` · 2026-11-21
- **Prazo de cancelamento:** a SysVelox não informa; diz apenas "confira o prazo". O prazo é regra da SEFAZ e está
  tratado na skill `tributacao-brasileira` (obrigações acessórias). **PENDENTE P-05** do lado da API: comportamento depois do prazo.
- Depois de cancelar, `GET /v1/notas/{id}/xml` continua devolvendo o XML autorizado **original**. O XML do evento de
  cancelamento (`procEventoNFe`, com protocolo próprio) sai de:
  - `GET /v1/notas/{id}/eventos` (lista eventos: cancelamento, carta de correção, inutilização, com `xml_url`);
  - `GET /v1/notas/{id}/eventos/{evento_id}/xml`.
  > Fonte: [S-03] §14 · essas duas rotas **não estão no OpenAPI 1.0.0**: **PENDENTE P-06**
- **Carta de correção** (CC-e): a SysVelox cita o evento na listagem, mas não documenta como emiti-la. **PENDENTE P-07**.

## Devolução de mercadoria (`finalidade: 4`)

> Correção de 2026-11-21: este título dizia "NF-e de entrada". A documentação **não** diz isso. O OpenAPI 1.0.0
> não tem campo de tipo de operação (entrada/saída, `tpNF`), e o exemplo da SysVelox é a devolução **ao fornecedor**
> (destinatário "Fornecedor Original", `ind_final: 0`), ou seja, uma nota de **saída** de devolução de compra.
> Se a API emite NF-e de **entrada** (necessária quando o cliente devolve à loja) não está documentado: **PENDENTE P-12**

Payload documentado [S-03] §13:

```json
{
  "company_id": "…",
  "documento_referenciado": "<chave de 44 dígitos da nota original>",
  "finalidade": 4,
  "nat_op": "Devolucao de mercadoria",
  "ind_final": 0,
  "ind_pres": 9,
  "payment_method": "sem_pagamento",
  "destinatario": { "documento": "…", "nome": "…", "endereco": { … } },
  "items": [ { … } ]
}
```

- O pagamento na devolução **precisa** ser `sem_pagamento` (`tPag=90`); outro método com valor gera rejeição. [S-03] §13
- O CFOP de devolução (ex.: 1202/2202) é escolha nossa, da skill `tributacao-brasileira`; a API não define.
- Quem é o "destinatário" numa devolução do **nosso cliente para nós** (nota de entrada emitida pela loja): a
  SysVelox exemplifica com "Fornecedor Original". O caso de entrada emitida pela loja na devolução de consumidor
  pessoa física precisa ser confirmado com o contador. **PENDENTE P-08**

## Contingência

Com a SEFAZ da UF fora do ar, a API ativa a contingência sozinha:
- a NF-e usa **EPEC** (`contingencia.tipo = "EPEC"`, `protocolo_resumo` preenchido);
- o documento sai com chave válida e pode circular e ser impresso;
- quando a SEFAZ volta, a API reconcilia sozinha e o documento vira `authorized`, sem reenvio.

> Fonte: [S-03] §14, [S-09] `Documento.contingencia` · 2026-11-21

## Guarda dos documentos

- A SysVelox guarda XML e PDF e permite baixá-los, mas **não informa por quanto tempo**. **PENDENTE P-09**.
- O prazo legal de guarda do XML pelo emitente é tratado na skill `tributacao-brasileira`.
- **DECISÃO DO PROJETO (adotada em 2026-11-30, `NotaFiscalService`):** ao chegar `authorized`, baixar e guardar o XML **no nosso armazenamento**
  (ex.: bucket S3 privado, só a chave no banco, como as imagens de produto) junto com `numero`, `serie`,
  `chave_acesso` e `protocolo`. Não depender só da SysVelox para a guarda legal.
- `autorizados_download_xml` permite incluir o CNPJ/CPF do contador para ele baixar o XML direto na SEFAZ. [S-03] §12
