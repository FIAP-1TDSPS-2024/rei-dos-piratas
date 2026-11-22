# Classificação fiscal: NCM, CEST e CFOP

> Última revisão: 2026-11-21 · Revisar quando: nova Resolução Gecex alterando a NCM, revisão da tabela de CFOP ou
> produto novo no catálogo da loja.

## NCM — tabela oficial

Fonte: JSON oficial do Portal Único Siscomex, "Vigente em 21/11/2026", ato Resolução Gecex 926/2026 [T-11].
Os códigos abaixo têm início de vigência em 01/04/2022.

| NCM | Descrição oficial | Observação para a loja |
|---|---|---|
| 49.01 | Livros, brochuras e impressos semelhantes, mesmo em folhas soltas. | posição dos livros |
| 4901.10.00 | Em folhas soltas, mesmo dobradas | — |
| 4901.91.00 | Dicionários e enciclopédias, mesmo em fascículos | — |
| 4901.99.00 | Outros | onde costuma estar o livro em geral |
| 49.02 | Jornais e publicações periódicas, impressos, mesmo ilustrados ou que contenham publicidade. | — |
| 4902.10.00 | Que se publiquem pelo menos quatro vezes por semana | — |
| 4902.90.00 | Outros | — |
| 4903.00.00 | Álbuns ou livros de ilustrações e álbuns para desenhar ou colorir, **para crianças**. | usado hoje na Shopee |
| 4911.91.00 | Estampas, gravuras e fotografias | pôsteres |
| 9503.00.22 | Outros bonecos, mesmo vestidos (subposição de "bonecos que representem somente seres humanos") | colecionáveis: conferir |
| 9503.00.39 | Outros (subposição de "brinquedos que representem animais ou seres não humanos") | colecionáveis: conferir |
| 9503.00.99 | Outros (brinquedos) | usado no cadastro inicial (V45) |

> Fonte: [T-11] · Consultado em 2026-11-21 · LEGISLAÇÃO (tabela oficial)

- **Mangá: 4901.99.00 ou 4903.00.00?** A descrição do 4903 limita a "álbuns ou livros de ilustrações… para
  crianças". A escolha depende do produto e das regras de classificação (notas explicativas do SH), não lidas aqui.
  **Decisão do contador: D-02.**
- **Colecionáveis (action figures):** a tabela distingue bonecos que representam só seres humanos (9503.00.2x) de
  seres não humanos (9503.00.3x). O cadastro inicial usa 9503.00.99 ("Outros"). **PENDENTE P-08**

## CEST

O CEST identifica mercadoria sujeita a **substituição tributária**. Livros imunes não têm ST; a tabela de CEST do
sistema está vazia.
> Situação: **a confirmar** (convênio do CEST não lido nesta versão). Necessário só se a loja vender produto em ST (**P-05**).

## CFOP

Ver `revenda-de-mercadorias.md` (tabela oficial [T-10]). Resumo para a loja:

| Situação | CFOP |
|---|---|
| venda dentro de SP | 5.102 |
| venda para outro estado, comprador contribuinte | 6.102 |
| venda para outro estado, comprador **não contribuinte** | 6.108 |
| cliente devolve (entrada) | 1.202 (SP) / 2.202 (outro estado) |

## Origem da mercadoria

Tabela da NF-e (0 a 8); a loja usa 0 (nacional) para mangá impresso no Brasil. Importado comprado no mercado interno
costuma ser 2.
> Situação: **a confirmar** no MOC da NF-e (as descrições carregadas no sistema vieram da migration V45). **PENDENTE P-03**

## Ligação com o sistema

Os códigos vão para o perfil `InformacaoFiscal` (painel `/web/informacoes-fiscais`). O domínio aceita CSOSN 300 só
com NCM 4901, 4902 ou 4903; essa regra é coerente com [T-01] art. 150, VI, "d", e a posição 4903 está incluída por
ser de livros ilustrados.
