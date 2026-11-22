# ICMS dentro de SP e nas vendas para outros estados

> Última revisão: 2026-11-21 · Revisar quando: alteração do RICMS-SP, da LC 123 ou, a partir de 2029, a cada ano da
> transição do ICMS (ver `reforma-tributaria.md`).

## Vendas dentro de SP

- O ICMS próprio da loja é recolhido **dentro do DAS**, pelo percentual de ICMS do Anexo I. A nota não destaca ICMS
  (campos de base e imposto inutilizados). [T-02] Anexo I e art. 13; [T-03] art. 59, § 4º · LEGISLAÇÃO
- **Livro imune:** não há ICMS, e o percentual do ICMS sai do DAS. [T-01] art. 150, VI, "d"; [T-03] art. 30 · LEGISLAÇÃO
- **Produto sujeito a ST em SP:** o ICMS da cadeia é recolhido por substituição; a receita é segregada no PGDAS-D
  ([T-02] art. 18, § 4º-A, I). Para a ST na entrada (art. 426-A), ver `difal-e-antecipacao.md`.
  Se algum produto não livro da loja está em ST em SP: **PENDENTE P-05**
> Consultado em 2026-11-21

## Vendas para outros estados

- **Saída:** o ICMS próprio da ME/EPP continua dentro do DAS, como nas vendas internas. [T-02] art. 13 · LEGISLAÇÃO
- **Venda a consumidor final não contribuinte de outro estado:** a Constituição manda aplicar a alíquota
  interestadual, cabendo ao estado de destino a diferença para a alíquota interna (DIFAL). [T-01] art. 155, § 2º, VII
  (EC 87/2015) · LEGISLAÇÃO. Se isso se aplica à loja do Simples, ver `difal-e-antecipacao.md` (resumo: o Convênio
  236/2021 não tem regra para o Simples; **PENDENTE P-06**).
- **Livro imune:** não há ICMS nem DIFAL na venda de livro imune, porque a imunidade é do imposto. · INTERPRETAÇÃO
  direta de [T-01] art. 150, VI, "d"
- **CFOP:** 6.102 ou 6.108, conforme o destinatário (ver `revenda-de-mercadorias.md`, **D-03**).

## Na nota

O emissor (SysVelox) calcula sozinho se a operação é interna ou interestadual (`idDest`), comparando a UF da loja com
a do destinatário. O CFOP e o CSOSN são nossos. (Ver skill `sysvelox-nfe`, `emissao-nfe.md`.)
