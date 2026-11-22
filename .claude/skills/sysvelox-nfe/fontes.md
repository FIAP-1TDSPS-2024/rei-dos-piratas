# Fontes — SysVelox

Registro único das fontes citadas nesta skill. Os demais arquivos citam pelo id (`[S-03]`).
Ao atualizar uma fonte, mude a data aqui e registre em `historico.md`.

Todas são documentação oficial publicada pela SysVelox (Clabtech) em `api.sysvelox.com`.

| Id | Fonte | Link | Consultado em | Observação |
|---|---|---|---|---|
| S-01 | Documentação (índice): autenticação, ambientes, sandbox, endpoints, status, idempotência, webhooks, erros | https://api.sysvelox.com/docs/ | 2026-11-21 | catálogo de erros completo |
| S-02 | Como começar (passo a passo) | https://api.sysvelox.com/docs/comecando.php | 2026-11-21 | planos, `company_id` UUID, produção |
| S-03 | Referência completa de campos NF-e/NFC-e | https://api.sysvelox.com/docs/referencia.php | 2026-11-21 | fonte principal do payload |
| S-04 | Empresas, notas recebidas (DF-e) e consultas | https://api.sysvelox.com/docs/empresas.php | 2026-11-21 | cadastro, certificado, numeração, GTIN, cClassTrib |
| S-05 | Exemplos de código (cURL, PHP, Node, Python, Java) | https://api.sysvelox.com/docs/exemplos.php | 2026-11-21 | modelos prontos para download |
| S-06 | Página para agentes de IA | https://api.sysvelox.com/docs/agentes.php | 2026-11-21 | prompt e checklist de validação no sandbox |
| S-07 | `llms.txt` (resumo para LLMs) | https://api.sysvelox.com/llms.txt | 2026-11-21 | "regras que mais causam erro" |
| S-08 | `llms-full.txt` (referência completa em texto) | https://api.sysvelox.com/llms-full.txt | 2026-11-21 | corpo dos webhooks por evento |
| S-09 | OpenAPI 3.1.0 — "SysVelox Fiscal API" versão `1.0.0` | https://api.sysvelox.com/openapi.json | 2026-11-21 | cópia em `referencias/snapshots/openapi-2026-11-21.json` (sha256 começa com `28678026082dbbcf`) |
| S-10 | Coleção Postman | https://api.sysvelox.com/postman_collection.json | 2026-11-21 | não copiada |

## Hierarquia quando as fontes divergem

1. **OpenAPI [S-09]** para nomes, tipos e formato de campos e endpoints.
2. **Referência de campos [S-03]** para regras de uso e comportamento.
3. As demais páginas.

Divergência encontrada: registre em `pendencias.md` (com as duas versões) e não escolha um lado sem confirmar
com o suporte da SysVelox.

## Fontes externas citadas pela própria SysVelox (não verificadas aqui)

A SysVelox cita normas da NF-e, como a NT 2020.006 (intermediador), o Informe Técnico 2025.002 v1.70
(cClassTrib), a NT 2026.008 (valor líquido em 2027) e a NT 2026.010 (DANFE com IBS/CBS). O conteúdo
dessas normas é tratado na skill `tributacao-brasileira`, que cita o Portal Nacional da NF-e como fonte.
