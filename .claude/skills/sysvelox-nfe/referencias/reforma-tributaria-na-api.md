# Reforma Tributária (IBS/CBS) na API SysVelox

> Última revisão: 2026-11-21 · Fontes: [S-03] §8, [S-04] §4, [S-07], [S-09] (`Item.cst_ibs_cbs`, `cclass_trib`, `ibs_cbs`, `unit_price_cents`)
> Natureza: DOCUMENTAÇÃO DA API. **Se** e **quanto** a loja deve informar de IBS/CBS é assunto da skill
> `tributacao-brasileira` (`reforma-tributaria.md`) e do contador.
> Revisar quando: a SysVelox avisar a ativação da NT 2026.008, sair revisão do Informe Técnico de cClassTrib ou virar o ano.

## Campos por item (hoje)

| Campo | Formato | Regra |
|---|---|---|
| `cst_ibs_cbs` | 3 dígitos | — |
| `cclass_trib` | 6 dígitos | par com o CST validado contra a tabela oficial (Informe Técnico 2025.002 v1.70, 173 códigos, segundo a SysVelox) |
| `ibs_cbs` | objeto | `base_cents`, `ibs_uf_aliquota`, `ibs_uf_valor_cents`, `ibs_mun_aliquota`, `ibs_mun_valor_cents`, `ibs_valor_cents`, `cbs_aliquota`, `cbs_valor_cents` |

- O grupo só entra no XML quando **os três** vêm juntos no item.
- A API **não calcula** alíquotas nem valores: "você calcula por fora e manda os valores prontos".
- A requisição é recusada com `422 INVALID_FIELD` quando o `cclass_trib`:
  - não existe na tabela;
  - pertence a outro CST;
  - não se aplica à NF-e;
  - está fora de vigência.

> Fonte: [S-03] §8, [S-09] · 2026-11-21

## Tabela de classificação tributária pela API

`GET /v1/fiscal/classificacao-tributaria` devolve a tabela CST × cClassTrib (cache de 24 h; `?atualizar=true` força
nova consulta, no máximo 1 por hora). Exige chave `sk_live_` e certificado A1 de produção
(`422 CERTIFICATE_NOT_FOUND` sem ele).
> Fonte: [S-04] §4 · 2026-11-21

## Adaptação para 2027 — NT 2026.008 (desligada)

- **Status na SysVelox:** desligado. A API só vai gerar os campos novos quando o schema oficial e as regras forem
  exigidos, com aviso por blog e e-mail antes.
- **O que muda a partir de 2027, segundo a SysVelox:**
  - IBS e CBS passam a vir dentro do `vProd`, e o `vNF` não soma esses tributos de novo;
  - surgem `vUnComLiq`, `vProdLiq` e `vProdLiqTot`.
- **Datas previstas pela SysVelox:** exigência pela SEFAZ em 01/03/2027, com homologação em 01/02/2027.
- **Para ficar pronto já:**
  - enviar `unit_price_cents` como preço **líquido**, sem IBS/CBS embutido;
  - não usar o total do XML (`vProd`/`vNF`) para conferir com o pedido;
  - validar os `cclass_trib` com a tabela oficial (Portal DF-e SVRS).
- **DANFE:** a NT 2026.010 inclui os totais de IBS/CBS/IS no layout. A SysVelox planeja atualizar o PDF em dezembro/2026.

> Fonte: [S-03] §8 "Adaptação para 2027", [S-09] `unit_price_cents` · 2026-11-21 · as datas da NT são da SysVelox;
> confirmar no Portal da NF-e pela skill `tributacao-brasileira`

## Decisão do projeto (proposta)

- O preço que mandamos é sempre o preço de venda do pedido (`ItemProdutoPedido.precoUnitario`), sem tributo somado.
  Isso já atende à recomendação para 2027.
- Os campos de IBS/CBS só entram no payload quando a skill `tributacao-brasileira` e o contador definirem o
  tratamento da loja (Simples Nacional) para cada ano. Até lá, **não** enviar o grupo. **PENDENTE P-11**
