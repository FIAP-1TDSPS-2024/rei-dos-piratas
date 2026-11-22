# DIFAL e antecipação tributária

> Última revisão: 2026-11-21 · Revisar quando: nova lei complementar ou convênio sobre DIFAL, alteração do art. 426-A
> do RICMS-SP, decisão do STF sobre antecipação por decreto.

São três situações diferentes. Não confundir:

## 1. DIFAL na **venda** a consumidor final não contribuinte de outro estado (EC 87/2015)

- **Constituição:** nas operações para consumidor final de outro estado, aplica-se a alíquota interestadual, e cabe
  ao estado de destino a diferença entre a sua alíquota interna e a interestadual.
  > [T-01] art. 155, § 2º, VII (redação da EC 87/2015) · LEGISLAÇÃO
- **STF:** a cobrança do DIFAL da EC 87/2015 exige **lei complementar**, com efeitos a partir de 2022.
  > [T-12] notícia oficial do STF de 24/02/2021 (RE 1287019, Tema 1093, e ADI 5469) · LEGISLAÇÃO (decisão judicial)
- A regulamentação atual é o **Convênio ICMS 236/2021**, que revogou o Convênio 93/2015 (cláusula décima).
  O texto do Convênio 236/2021 **não tem cláusula específica para optantes do Simples Nacional**, ao contrário da
  cláusula nona do Convênio 93/2015.
  > [T-08] · 2026-11-21 · LEGISLAÇÃO (busca no texto integral por "Simples", "microempresa" e "pequeno porte": nenhuma ocorrência)
- A LC 123 lista o DIFAL pago fora do DAS só para as **compras** de outros estados (art. 13, § 1º, XIII, "g" e "h").
  > [T-02] · LEGISLAÇÃO
- **Situação para a loja:** se a empresa do Simples recolhe DIFAL nas vendas a consumidor final de outro estado
  **não está confirmado** nas fontes lidas. Depende da LC 190/2022 e da legislação de cada estado de destino.
  **PENDENTE P-06** · Para **livro imune** não há DIFAL (não há ICMS).
- **No emissor:** a SysVelox cita um campo `icms_uf_dest` para DIFAL, que não está no OpenAPI (skill `sysvelox-nfe`, P-02).

## 2. DIFAL e antecipação nas **compras** de outros estados

Ficam fora do DAS e são recolhidos à parte pela ME/EPP:
- o ICMS nas compras de outros estados sujeitas a **antecipação**, com ou sem encerramento de tributação (sem
  encerramento, cobra-se a diferença entre a alíquota interna e a interestadual) [T-02] art. 13, § 1º, XIII, "g";
- a **diferença entre a alíquota interna e a interestadual** nas compras de outros estados não sujeitas a
  antecipação [T-02] art. 13, § 1º, XIII, "h".

O DIFAL das alíneas "g" e "h" é calculado com as alíquotas aplicáveis a empresas fora do Simples. [T-02] art. 13, § 5º

> Consultado em 2026-11-21 · LEGISLAÇÃO

- **Como SP exige isso** nas compras da loja (ex.: mangás comprados de editoras ou distribuidores de outros estados):
  **não confirmado** nas fontes lidas. Para livro imune não há ICMS a antecipar. **PENDENTE P-07**

## 3. Antecipação em SP na entrada de mercadoria **sujeita a ST** (RICMS-SP, art. 426-A)

- Na entrada em SP de mercadoria vinda de outro estado e sujeita ao regime de ST (arts. 313-A a 313-Z20 do RICMS), o
  destinatário paulista recolhe antecipadamente o imposto da operação própria do remetente e, se for o caso, o das
  operações seguintes, salvo se o remetente já reteve o imposto.
  > [T-13] RICMS-SP, art. 426-A, caput e § 1º · 2026-11-21 · LEGISLAÇÃO
- **Simples:** para a SEFAZ-SP, o optante do Simples recolhe por esse artigo, "sem levar em consideração o tratamento
  dispensado a tais mercadorias nos termos do Simples Nacional".
  > [T-14] Resposta à Consulta 29281M1/2026 · 2026-11-21 · INTERPRETAÇÃO (SEFAZ-SP, para o caso consultado)
- Alcance para a loja: só se comprar de outro estado mercadoria **sujeita a ST em SP**. Livros não estão nesse regime
  por serem imunes; para os demais produtos, ver **P-05**.
- Há discussão judicial sobre antecipação instituída por decreto. Não foi verificada em fonte primária; não usar como base.
