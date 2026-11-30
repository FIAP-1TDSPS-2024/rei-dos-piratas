# Pendências — Melhor Envio

O que a documentação lida (ver `fontes.md`) não responde. Não trate como fato: confirme e registre a fonte.

| Id | Pergunta | Onde procurar | Como resolver |
|---|---|---|---|
| ME-01 | Quais serviços/transportadoras exigem `options.invoice.key` e quais aceitam envio comercial sem ela | [M-01], [M-03] não listam | testar no sandbox cada serviço usado; perguntar ao suporte |
| ME-02 | Formato do erro de saldo insuficiente na compra (`checkout`) | [M-04] não informa | provocar no sandbox |
| ME-03 | A chave da NF-e é validada (44 dígitos, SEFAZ, valor da nota x valor segurado)? Em que etapa (cart, checkout, generate)? | [M-01], [M-04], [M-05] não informam | enviar chave inválida no sandbox e observar |
| ME-04 | Documentação de cotação, webhooks e OAuth ainda não foi lida para esta skill | `docs.melhorenvio.com.br` | ler e incluir em `referencias/` |
