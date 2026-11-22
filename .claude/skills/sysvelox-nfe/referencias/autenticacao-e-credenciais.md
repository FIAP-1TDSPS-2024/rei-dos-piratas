# Autenticação, ambientes e credenciais

> Última revisão: 2026-11-21 · Revisar quando: mudar o OpenAPI [S-09], os planos ou o processo de produção.

## Chave de API

- Toda requisição leva `Authorization: Bearer <chave>`. Formatos: `sk_test_…` (teste) e `sk_live_…` (produção).
  > Fonte: [S-01], [S-09] (`securitySchemes.bearerAuth`) · Consultado em 2026-11-21 · DOCUMENTAÇÃO DA API
- A chave completa só aparece uma vez, na criação. A SysVelox guarda só o hash SHA-256: se perder, gere outra.
  As chaves podem ser revogadas a qualquer momento (rotação sem parada).
  > Fonte: [S-01] · 2026-11-21 · DOCUMENTAÇÃO DA API
- Gerar `sk_live_` exige o CPF do responsável, no painel.
  > Fonte: [S-02], passo 7 · 2026-11-21 · DOCUMENTAÇÃO DA API

## Ambiente vem da chave, nunca do payload

- `sk_test_` nunca autoriza documento fiscal real. Sem certificado de teste cadastrado, roda em **sandbox**:
  - valida o payload, monta e assina o XML com certificado descartável e devolve autorização simulada;
  - `GET /v1/notas/{id}` traz `"simulado": true`, o protocolo começa com `999` e o XML sai com `tpAmb=2`;
  - funcionam emissão, consulta, XML, PDF e cancelamento.
- Com um certificado também no ambiente de teste, deixa de ser sandbox e passa a usar a **SEFAZ de homologação**.
  Rejeições que dependem de regra real da SEFAZ (ex.: situação cadastral do destinatário) só aparecem aí.
- `sk_live_` só emite contra a SEFAZ de produção.
  > Fonte: [S-01] (Ambientes; Sandbox) · 2026-11-21 · DOCUMENTAÇÃO DA API

## Cadastro da empresa e `company_id`

- A empresa (CNPJ) é cadastrada no painel ou por `PUT /v1/empresas/{cnpj}`. O `crt` aceita 1 (Simples Nacional),
  2 (Simples, excesso de sublimite), 3 (Regime Normal) e 4 (MEI).
  > Fonte: [S-04] §1 · 2026-11-21 · DOCUMENTAÇÃO DA API
- O `company_id` usado na emissão:
  - o guia e o `llms.txt` dizem que é um **UUID de 36 caracteres** (coluna "ID da empresa" do painel);
  - a referência de campos e o OpenAPI dizem "ID da empresa (CNPJ)".
  > Fonte: [S-02] passo 4, [S-07] vs [S-03] §1 e [S-09] `EmitirNfDocumento.company_id` · 2026-11-21 · **PENDENTE P-01**
- A numeração só sobe. Quem vem de outro emissor informa o último número já usado
  (`PUT /v1/empresas/{cnpj}/numeracao` com `modelo`, `serie`, `ambiente`, `ultimo_numero`), porque reemitir um
  número usado gera a rejeição 539 (duplicidade).
  > Fonte: [S-04] §1 · 2026-11-21 · DOCUMENTAÇÃO DA API
- Uma chave `sk_test_` não grava nada de produção (`403 FORBIDDEN_ENVIRONMENT`).
  > Fonte: [S-01] catálogo de erros, [S-04] · 2026-11-21 · DOCUMENTAÇÃO DA API

## Certificado A1

- Enviado pelo painel ou por `PUT /v1/empresas/{cnpj}/certificado` com `ambiente`, `arquivo_base64` (.pfx) e `senha`.
  Reenviar o mesmo arquivo responde `200 "unchanged"`. A chave privada nunca sai da API; a senha é criptografada ao chegar.
  > Fonte: [S-04] §1, [S-02] passo 7, [S-08] · 2026-11-21 · DOCUMENTAÇÃO DA API
- Emissão em produção sem certificado: o POST responde 202 e o documento termina `rejected` com
  `rejeicao.codigo = NO_CERTIFICATE`. Certificado vencido: `CERTIFICATE_EXPIRED`.
  > Fonte: [S-01] status e catálogo · 2026-11-21 · DOCUMENTAÇÃO DA API

## Limites e franquia

- Rate limit por chave em janela fixa de 1 minuto, com `X-RateLimit-Limit`, `X-RateLimit-Remaining` e `X-RateLimit-Reset`.
  Excedeu: `429 RATE_LIMIT_EXCEEDED` com `Retry-After`. Por plano: Free 60/min, Start 120, Plus 300, Pro 1.200, Scale 6.000.
- Franquia mensal nos headers `X-Usage-Limit`, `X-Usage-Remaining` e `X-Usage-Reset`.
  - Free: 100 documentos por mês em produção (`402 FRANCHISE_EXCEEDED`) e 100 de teste por dia (`429 TEST_DAILY_LIMIT`).
  - Limite mensal por empresa: `429 COMPANY_LIMIT_EXCEEDED`.
- CNPJs por conta: Free 1, Start 10, Plus 30, Pro e Scale sem limite.
  > Fonte: [S-01] Erros, [S-02] passos 1–2, [S-07] · 2026-11-21 · DOCUMENTAÇÃO DA API (valores comerciais podem mudar: confira em https://api.sysvelox.com/planos/)

## Decisões do projeto

- Variáveis de ambiente (nomes sugeridos, ainda não criados no código): `SYSVELOX_URL`
  (padrão `https://api.sysvelox.com`), `SYSVELOX_API_KEY`, `SYSVELOX_COMPANY_ID`, `SYSVELOX_WEBHOOK_SECRET`.
  Seguem a regra do AGENTS.md: `${VARIAVEL:padrao-seguro}`, documentadas no AGENTS.md e no README; nunca valor real.
  > DECISÃO DO PROJETO (proposta; confirmar ao implementar)
- Antes de ir para produção, validar no sandbox o checklist da própria SysVelox:
  - a nota chega a `authorized` com `"simulado": true`;
  - número e chave foram guardados, e o XML e o PDF baixados;
  - reenviar a mesma venda (mesma `Idempotency-Key`) não cria outra nota;
  - um NCM inválido devolve 422 com o campo;
  - o webhook confere a assinatura.
  > Fonte: [S-06] "Valide no sandbox antes de ir para produção" · 2026-11-21 · DOCUMENTAÇÃO DA API
- Desenvolvimento e CI usam `sk_test_` em sandbox. Os testes automatizados do repositório não chamam a API:
  usam WireMock com os exemplos de `exemplos.md`.
  > DECISÃO DO PROJETO (regra do AGENTS.md)
