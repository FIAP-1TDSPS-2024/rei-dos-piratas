---
name: tributacao-brasileira
description: Legislação fiscal que vale para o Rei dos Piratas — loja de mangás (livros, NCM capítulo 49) e produtos colecionáveis, optante pelo Simples Nacional, estabelecida em São Paulo, que revende mercadorias a consumidor final pela internet. Cobre DAS e Anexo I, imunidade dos livros, ICMS dentro e fora de SP, DIFAL e antecipação, NCM/CEST/CFOP, transição para IBS e CBS (EC 132/2023, LC 214/2025) e obrigações acessórias (NF-e, PGDAS-D, DEFIS, DeSTDA), sempre com fonte primária e data. Use ao decidir códigos fiscais (perfil InformacaoFiscal), ao montar regras de nota fiscal ou ao responder dúvidas tributárias. Não substitui o contador.
---

# Tributação brasileira — Rei dos Piratas

Base de conhecimento tributário do projeto, com a fonte de cada regra. Responda sempre em **português (pt-BR)**.

## Contexto da empresa (premissas desta skill)

> Natureza: PREMISSA DO PROJETO. Se alguma mudar, revise toda a skill.

- Optante pelo **Simples Nacional** (CRT 1), atividade de **comércio**, ou seja, revenda de mercadoria adquirida de terceiros.
- Estabelecida em **São Paulo**; vende para todo o Brasil pela internet, principalmente para **consumidor final pessoa física**.
- Produtos: **mangás** (livros, NCM capítulo 49), novos e usados, e eventualmente outros itens (ex.: colecionáveis, NCM 9503).

## Regras de uso desta skill (leia antes de responder)

1. **Fonte primária ou nada.** Toda regra tem etiqueta com fonte (`[T-xx]` de `fontes.md`), data da consulta e vigência.
   Blog e consultoria não são fonte; no máximo indicam onde procurar.
2. **Quatro naturezas, nunca misturadas:**
   - `LEGISLAÇÃO`: o que a norma diz;
   - `INTERPRETAÇÃO`: leitura de órgão (ex.: resposta à consulta da SEFAZ) ou entendimento usual, sempre com quem disse;
   - `DECISÃO DO CONTADOR`: só vale depois de registrada em `decisoes-do-contador.md`, com data e responsável;
   - `PREMISSA DO PROJETO`: hipótese de trabalho, sujeita a confirmação.
3. **Nunca invente** alíquota, código, prazo ou regra. O que não foi confirmado numa fonte primária leva
   `Situação: a confirmar` e vai para `pendencias.md`. Na dúvida, responda "não confirmado" e aponte a pendência.
4. **Decisão fiscal da loja é do contador.** Esta skill mostra o que a lei diz e as opções; a escolha do código
   (CSOSN, CFOP, NCM) entra no sistema depois de registrada em `decisoes-do-contador.md`.
5. **Vigência importa.** Antes de usar uma regra com data (reforma tributária, NT da NF-e), confira se a data de hoje
   está dentro da vigência indicada. Se a última revisão do arquivo tiver mais de 6 meses, avise.
6. **Atualizar sem reescrever.** Informação nova entra no arquivo do tema, com etiqueta e data. A fonte nova entra em
   `fontes.md` e a mudança em `historico.md`. Regra que deixou de valer não é apagada: é marcada com a data final.

## Índice

| Arquivo | Tema |
|---|---|
| `referencias/simples-nacional.md` | DAS, Anexo I, alíquota efetiva, segregação de receitas, sublimite |
| `referencias/imunidade-livros.md` | imunidade constitucional, efeito no DAS, PIS/COFINS dos livros, IBS/CBS |
| `referencias/revenda-de-mercadorias.md` | o que a revenda implica (CFOP, IPI, crédito, frase obrigatória) |
| `referencias/icms-sp-e-interestadual.md` | ICMS dentro de SP e nas vendas para outros estados |
| `referencias/difal-e-antecipacao.md` | DIFAL de venda a consumidor final, DIFAL e antecipação nas compras, art. 426-A do RICMS-SP |
| `referencias/classificacao-fiscal.md` | NCM (tabela oficial), CEST e CFOP |
| `referencias/reforma-tributaria.md` | EC 132/2023, LC 214/2025, cronograma 2026–2033, Simples e IBS/CBS |
| `referencias/obrigacoes-acessorias.md` | NF-e (cancelamento, guarda, Lei 12.741), PGDAS-D, DEFIS, DeSTDA |
| `fontes.md` | registro das fontes (T-xx) com link, data de consulta e vigência |
| `decisoes-do-contador.md` | decisões fiscais tomadas pelo contador (com data e responsável) |
| `pendencias.md` | dúvidas abertas e o que falta para fechar cada uma |
| `historico.md` | o que mudou em cada atualização |

Para a integração técnica com o emissor de NF-e (campos, endpoints), use a skill `sysvelox-nfe`.
