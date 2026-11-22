# Reforma tributária: IBS, CBS e o Simples Nacional

> Última revisão: 2026-11-21 · Revisar quando: virada de cada ano (2027, 2029–2033), alteração da LC 214/2025
> (já alterada pela LC 227/2026), nova resolução do CGSN (a CGSN 190/2026 prevê mudanças a partir de 01/01/2027)
> e notas técnicas da NF-e (NT 2026.008).

## Os tributos novos

- **IBS** (estados e municípios) e **CBS** (União) substituem ICMS, ISS, PIS e COFINS.
- IBS e CBS seguem as mesmas regras de fato gerador, base, imunidades, regimes e créditos. [T-01] CF, art. 149-B
- **Livros são imunes** ao IBS e à CBS. [T-07] LC 214/2025, art. 9º, IV

> Consultado em 2026-11-21 · LEGISLAÇÃO

## Cronograma

| Ano | O que acontece | Fonte |
|---|---|---|
| 2026 | IBS 0,1% (estadual) e CBS 0,9%, compensáveis com PIS/COFINS | [T-06] ADCT art. 125; [T-07] arts. 343, 346, 348 |
| 2026, **Simples** | as alíquotas de 2026 "**não serão aplicadas** em relação às operações dos contribuintes optantes pelo Simples Nacional" | [T-07] art. 348, III, "c" |
| 2027 | CBS cobrada; **PIS e COFINS extintos**; IPI reduzido a zero (exceto Zona Franca) | [T-06] ADCT art. 126 |
| 2027–2028 | IBS 0,05% estadual + 0,05% municipal; CBS reduzida em 0,1 ponto | [T-06] ADCT art. 127; [T-07] arts. 344, 347 |
| 2029–2032 | ICMS e ISS a 9/10 (2029), 8/10 (2030), 7/10 (2031) e 6/10 (2032) das alíquotas | [T-06] ADCT art. 128 |
| 2033 | ICMS e ISS extintos | [T-06] ADCT art. 129 |

> Consultado em 2026-11-21 · LEGISLAÇÃO

## O Simples Nacional na reforma

- O optante pelo Simples fica sujeito às regras do Simples. [T-07] art. 41, § 2º
- Ele **pode optar** por apurar e recolher IBS e CBS pelo **regime regular**, nos termos da LC 123. [T-07] art. 41, §§ 3º e 4º
- Quem recebeu ressarcimento de créditos no ano corrente ou anterior não pode deixar o regime regular. [T-07] art. 41, § 5º

> Consultado em 2026-11-21 · LEGISLAÇÃO

- Como o IBS/CBS entra no DAS a partir de 2027 e como funciona a opção: depende da LC 123 alterada e da Resolução
  CGSN 190/2026, **não lidas** nesta versão. **PENDENTE P-09**
- Vale optar pelo regime regular? Para vender sobretudo a pessoa física, o crédito gerado ao comprador importa pouco.
  > Decisão estratégica do contador: **D-04**

## Na nota fiscal

- A NF-e já tem campos de IBS/CBS por item (`cst_ibs_cbs`, `cclass_trib` e valores; skill `sysvelox-nfe`,
  `reforma-tributaria-na-api.md`).
- Se o optante do Simples precisa preencher esses campos em 2026 e a partir de 2027: **não confirmado** em fonte
  primária (notas técnicas do Portal da NF-e). **PENDENTE P-10**
- Para **livro imune**, o par CST/cClassTrib deve indicar imunidade. O código exato vem da tabela oficial de
  classificação tributária. **PENDENTE P-10**
