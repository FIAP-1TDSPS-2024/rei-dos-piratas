# Decisões do contador

Decisões fiscais que só o contador (ou quem responde tecnicamente pela contabilidade) pode tomar.
Uma decisão só vale para o sistema depois de registrada aqui com: **data, responsável, decisão, fundamento** e
**vigência**. Ao registrar, atualize o perfil fiscal no painel (`/web/informacoes-fiscais`) e o `historico.md`.

## Em aberto

| Id | Decisão | Situação atual | O que a legislação diz | Impacto |
|---|---|---|---|---|
| D-01 | Mangá é "livro" para a imunidade (CSOSN `300`) ou receita tributada (CSOSN `102`, como hoje na Shopee)? | Shopee: CSOSN 102 | imunidade de impostos sobre livros ([T-01] art. 150, VI, "d"); no DAS, a receita imune paga só os tributos não alcançados ([T-03] art. 30) | com imunidade, o ICMS (cerca de 1/3 do DAS) sai da guia nas vendas de mangá |
| D-02 | NCM dos mangás: `4901.99.00` (outros livros) ou `4903.00.00` (álbuns ou livros de ilustrações para crianças, como hoje)? | Shopee: 4903.00.00 | descrições oficiais em [T-11] (ver `classificacao-fiscal.md`) | classificação correta da nota; base para D-01 |
| D-03 | CFOP das vendas para outros estados a pessoa física: `6.108` (destinada a não contribuinte) ou `6.102` (como hoje)? | Shopee: 6.102 | nota do 6.108: "Quaisquer operações de venda destinadas a não contribuintes deverão ser classificadas neste código" ([T-10]) | código correto da nota interestadual |
| D-04 | A partir de 2027: manter IBS/CBS dentro do Simples ou optar pelo regime regular? | — | opção prevista em [T-07] art. 41, §§ 3º a 5º | carga tributária e obrigações a partir de 2027 |
| D-05 | `modFrete` da venda: `0` (frete contratado pela loja, que compra a etiqueta no Melhor Envio e repassa o valor no pedido) ou outro? | Provisório do projeto (2026-11-30): `0`, em `NFE_MODALIDADE_FRETE` | o código indica quem contrata o frete (0 remetente, 1 destinatário, 2 terceiros), não quem transporta; **sem fonte primária na skill** | modalidade de frete da nota |
| D-06 | `indPres` da venda pelo site: `2` (operação não presencial, pela internet)? | Provisório do projeto (2026-11-30): `2`, em `NFE_INDICADOR_PRESENCA` | pendente P-11 (NT 2020.006 e NT 2026.002) | indicador de presença da nota |

## Registradas

(nenhuma até 2026-11-21)

### Modelo de registro

```markdown
### D-0X — <título>
- Data: AAAA-MM-DD · Responsável: <nome / CRC>
- Decisão: <o que foi decidido>
- Fundamento: <norma ou parecer, com id de fonte>
- Vigência: a partir de AAAA-MM-DD (até … se for o caso)
- Aplicação no sistema: <perfil fiscal alterado, data>
```
