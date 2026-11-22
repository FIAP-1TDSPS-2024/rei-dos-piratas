# Obrigações acessórias e regras da NF-e

> Última revisão: 2026-11-21 · Revisar quando: alteração do Ajuste SINIEF 07/2005, da Resolução CGSN 140/2018, da
> Portaria CAT 23/2016 ou nova nota técnica da NF-e.

## NF-e — emissão e conteúdo

- **Frases obrigatórias** da ME/EPP (informações complementares): "DOCUMENTO EMITIDO POR ME OU EPP OPTANTE PELO SIMPLES
  NACIONAL" e "NÃO GERA DIREITO A CRÉDITO FISCAL DE IPI"; campos de base e imposto próprio inutilizados.
  > [T-03] Resolução CGSN 140/2018, art. 59, § 4º · 2026-11-21 · LEGISLAÇÃO
- **Valor aproximado dos tributos** (Lei da Transparência): na venda ao consumidor, o documento fiscal informa o valor
  aproximado da totalidade dos tributos federais, estaduais e municipais, apurado por mercadoria.
  > [T-05] Lei 12.741/2012, art. 1º, caput e § 1º · 2026-11-21 · LEGISLAÇÃO · a SysVelox calcula esse valor (skill `sysvelox-nfe`)
- **Códigos da venda pela internet** (`indPres`) **e do PIX** (`tPag`): só há fonte secundária. Ela cita a NT 2020.006
  (intermediador e indicador de presença), o IT 2024.002 (PIX dinâmico 17 e estático 20) e a NT 2026.002 (mudança
  no `indPres`). **PENDENTE P-11**: ler as notas no Portal da NF-e. A SysVelox envia PIX como `tPag=99` (P-03 da skill
  `sysvelox-nfe`).

## NF-e — cancelamento

- Em prazo **não superior a 24 horas** da autorização de uso, o emitente pode pedir o cancelamento, **desde que não
  tenha havido a circulação da mercadoria** (nem vinculação a duplicata escritural).
- Em casos excepcionais, cada estado pode aceitar o cancelamento **extemporâneo**.
- A cláusula décima segunda-A, com efeitos a partir de 03/08/2026, trata de prazo de 168 horas só para o caso de
  outra NF-e emitida em contingência para a mesma operação.

> [T-09] Ajuste SINIEF 07/2005, cláusulas décima segunda e décima segunda-A · 2026-11-21 · LEGISLAÇÃO

- **Consequência para o sistema:** o cancelamento de pedido **depois de enviado** (mercadoria em circulação) não pode
  ser resolvido cancelando a NF-e. A saída é a devolução, com nota de entrada.
  > INTERPRETAÇÃO direta da cláusula décima segunda · confirmar o procedimento com o contador (**P-04**)
- Regras do cancelamento extemporâneo em SP: **PENDENTE P-12**

## NF-e — guarda do XML

- O emitente mantém a NF-e em arquivo digital, sob sua guarda e responsabilidade, **pelo prazo estabelecido na
  legislação tributária**, mesmo fora da empresa, e a disponibiliza ao Fisco quando solicitado.
  > [T-09] Ajuste SINIEF 07/2005, cláusula décima · 2026-11-21 · LEGISLAÇÃO
- O número de anos desse prazo não foi lido nesta versão (CTN e legislação estadual). **PENDENTE P-13** · Decisão do
  projeto (skill `sysvelox-nfe`): guardar o XML no nosso armazenamento, sem depender só do emissor.

## Simples Nacional — declarações federais

- **PGDAS-D:** apuração mensal e pagamento do DAS até o dia 20 do mês seguinte. [T-03] art. 40 · LEGISLAÇÃO
- **DEFIS:** anual, entregue pelo PGDAS-D até **31 de março** do ano seguinte. [T-03] art. 72, § 1º · LEGISLAÇÃO
  (a Resolução CGSN 190/2026 prevê alteração a partir de 01/01/2027)

## São Paulo — DeSTDA

- Declaração mensal sobre **substituição tributária, diferencial de alíquotas e antecipação** dos optantes do Simples,
  criada pelo Ajuste SINIEF 12/2015. Em SP, regulada pela Portaria CAT 23/2016 e exigida de todos os contribuintes
  paulistas do Simples, **exceto o MEI**.
- Transmitida pelo aplicativo SEDIF-SN até o **dia 28** do mês seguinte (ou primeiro dia útil seguinte).

> [T-15] página oficial da SEFAZ-SP · 2026-11-21 · LEGISLAÇÃO (resumo da SEFAZ-SP; texto da Portaria CAT 23/2016 não lido)

- Quem prepara (normalmente o contador) e se há envio "sem movimento" quando não houver ST, DIFAL ou antecipação no mês:
  **PENDENTE P-14**
