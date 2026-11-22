---
name: sysvelox-nfe
description: Integração do Rei dos Piratas com a SysVelox Fiscal API para emitir, acompanhar, cancelar e guardar NF-e (modelo 55) — autenticação por chave sk_test/sk_live, Idempotency-Key, payload de POST /v1/nfe campo a campo, status assíncronos, webhooks com HMAC, rejeições, devolução e campos de IBS/CBS da Reforma Tributária. Use ao planejar, implementar, testar ou revisar qualquer código da integração de nota fiscal, ou ao responder dúvidas sobre a API SysVelox. Para "qual código fiscal usar" (CFOP, CSOSN, NCM, DIFAL), use a skill tributacao-brasileira.
---

# SysVelox Fiscal API — NF-e

Guia da integração com a SysVelox para emitir NF-e. Tudo o que está aqui veio da documentação oficial
da SysVelox, com a fonte e a data de cada informação. Responda sempre em **português (pt-BR)**.

## Regras de uso desta skill (leia antes de responder ou codar)

1. **Fonte da verdade para nomes de campos e endpoints:** o OpenAPI guardado em
   `referencias/snapshots/openapi-2026-11-21.json` (versão `1.0.0`). Se um campo não está lá nem na
   referência de campos ([S-03]), **não existe para nós**: registre em `pendencias.md` e pergunte.
2. **Nunca invente** parâmetro, código de erro, prazo, limite ou comportamento da API. Na dúvida, diga
   "não confirmado na documentação" e aponte a pendência.
3. **A API não escolhe códigos fiscais.** NCM, CFOP, CSOSN, CST e valores de IBS/CBS vêm do nosso sistema
   (perfil `InformacaoFiscal`) e são decididos com base na skill `tributacao-brasileira` e no contador.
4. **Cada afirmação importante tem etiqueta** com fonte, data de consulta e natureza:
   `DOCUMENTAÇÃO DA API` (o que a SysVelox escreveu), `DECISÃO DO PROJETO` (o que decidimos aqui) ou
   `PENDENTE` (não confirmado).
5. **Segurança do projeto prevalece** (AGENTS.md): chave da API, segredo do webhook e senha do certificado só
   em variáveis de ambiente; nunca em código, log, teste ou commit. Testes nunca chamam a API real (WireMock).
6. **Documentação mudou?** Atualize o snapshot do OpenAPI com a nova data, compare com o anterior, ajuste os
   arquivos afetados e registre em `historico.md`. Não apague o que mudou sem anotar.

## Fluxo resumido da NF-e

1. `POST /v1/nfe` com `Authorization: Bearer sk_…`, `Idempotency-Key` (obrigatório) e JSON → `202 {"id","tipo","status":"processando"}`.
2. Resultado assíncrono: webhook `nfe.authorized` / `nfe.rejected` / `nfe.cancelled` (assinado com HMAC) ou `GET /v1/notas/{id}` a cada ~2 s.
3. `authorized` → gravar `numero`, `serie`, `chave_acesso`, `protocolo`; baixar XML (`/xml`) e DANFE (`/danfe?tipo=a4`).
4. `rejected` → corrigir dado/cadastro e emitir de novo; `error` → transitório, continuar consultando.
5. Cancelamento: `POST /v1/notas/{id}/cancelamento` com `justificativa` (15+ caracteres), síncrono, só em `authorized`.

## Índice

| Arquivo | Conteúdo |
|---|---|
| `referencias/autenticacao-e-credenciais.md` | chaves, ambientes, sandbox, cadastro da empresa e certificado, limites |
| `referencias/emissao-nfe.md` | `POST /v1/nfe` campo a campo: raiz, destinatário, itens, pagamento, frete, IBS/CBS |
| `referencias/exemplos.md` | requisições e respostas da documentação, com a origem de cada uma |
| `referencias/status-e-rejeicoes.md` | status, formato de erro, catálogo de códigos HTTP e da API, rejeições da SEFAZ |
| `referencias/consulta-cancelamento-documentos.md` | consulta, XML/DANFE, eventos, cancelamento, devolução, contingência, guarda |
| `referencias/webhooks.md` | eventos, corpo, assinatura HMAC, retentativas, idempotência do nosso lado |
| `referencias/reforma-tributaria-na-api.md` | `cst_ibs_cbs`, `cclass_trib`, `ibs_cbs`, NT 2026.008 (2027) |
| `referencias/mapeamento-rei-dos-piratas.md` | como o nosso domínio vira o payload e onde isso entra no código |
| `referencias/snapshots/` | cópias datadas do `openapi.json` |
| `fontes.md` | registro das fontes (S-xx) com link e data de consulta |
| `pendencias.md` | o que a documentação não responde ou onde ela se contradiz |
| `historico.md` | o que mudou em cada atualização desta skill |
