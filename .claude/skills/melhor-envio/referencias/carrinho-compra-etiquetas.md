# Carrinho, compra e etiquetas

> Última revisão: 2026-11-30 · Fontes: [M-01] a [M-05] · Natureza: DOCUMENTAÇÃO DA API, salvo indicação.

## Inserir envio no carrinho — `POST /api/v2/me/cart` [M-01]

Cabeçalhos: `Accept`, `Content-Type`, `Authorization: Bearer`, `User-Agent` (nome da aplicação e e-mail técnico).

Obrigatórios na raiz: `service` (id do serviço), `from`, `to`, `products`, `volumes`. `agency` só para Latam Cargo,
Azul Cargo e Buslog com token gerado no painel; fora disso, não enviar.

- `from`/`to`: `name`, `document`, `company_document`, `address`, `number`, `district`, `city`, `country_id`,
  `postal_code`, `state_abbr` (marcados como obrigatórios no schema; o texto diz que pessoa física envia só
  `document` e pessoa jurídica envia `company_document`). Opcionais: `complement`, `note`, `phone`, `email`;
  `state_register` (IE) e `economic_activity_code` (CNAE, obrigatório para LATAM) conforme o caso.
- `products[]`: `name`, `quantity`, `unitary_value` (strings). Usados na declaração de conteúdo e na DCe.
- `volumes[]`: `height`, `width`, `length` (inteiros), `weight`. Correios, J&T e Loggi não aceitam vários volumes
  numa requisição: uma chamada por volume [M-01][M-03].
- `options`: `insurance_value` (valor segurado, em geral a soma dos produtos da nota ou da declaração),
  `receipt`, `own_hand`, `reverse`, `non_commercial` (todos obrigatórios no schema), `invoice`
  (`invoice.key`, obrigatório se o objeto for enviado), `dce` (`dce.key`), `platform` (a página escreve também
  "plataform"; sem ele vale o nome do aplicativo), `tags[]` e `reminder` (anotação na etiqueta).

### Nota fiscal x declaração de conteúdo [M-01][M-03]

- **Envio comercial:** "é obrigatório enviar a chave da Nota Fiscal no campo `options.invoice.key`", além da
  inscrição estadual em `from.state_register`.
- **Envio não comercial** (`non_commercial: true`, declaração de conteúdo): `options.invoice` não deve ser enviado;
  `from.state_register` vazio ou "ISENTO". É "permitido apenas para pessoas físicas e pessoas jurídicas não
  contribuintes do ICMS" [M-03]. **A loja é contribuinte: envio sempre comercial, com a chave da NF-e.**
- As regras "variam conforme transportadora e a unidade federativa" [M-03]; a documentação não lista quais
  serviços exigem a chave (**PENDENTE ME-01**). Azul aceita envio comercial pela API só com o XML da NF-e em JSON
  (`options.invoice.xml_content`), e Azul Cargo não vende etiqueta pela API [M-01][M-03].
- DCe (declaração de conteúdo eletrônica): integrada à SEFAZ a partir de 06/04/2026 [M-01]. Não se aplica a nós.

### Resposta (201) [M-01]

`id` (UUID do envio; "Salve este `id` para os próximos passos"), `protocol` (ex.: `ORD-...`), `price`, `discount`,
`delivery_min`, `delivery_max`, `status` (`pending`), `insurance_value`, dimensões, `non_commercial`, datas
(`paid_at`, `generated_at`, `posted_at`, `delivered_at`, `canceled_at`, `expired_at`...), `products`, `volumes`.
Erro 422: `{"error": {"volumes": ["Peso do pacote 1 não informado"]}}`.

### Alteração e remoção [M-02][M-03]

- **Não existe edição:** "É na requisição de inserir frete no carrinho que são fornecidas as informações completas
  do envio, não sendo possível alterar posteriormente." [M-03] Para corrigir, remover e inserir de novo
  (INTERPRETAÇÃO: a página não diz isso explicitamente).
- Remoção: `DELETE /api/v2/me/cart/{id}`, sem corpo, `204`. Id inexistente: 400 `"No query results for model [App\\Order]."`.
- O envio fica disponível para compra por **7 dias**; depois é cancelado automaticamente [M-03].

## Compra — `POST /api/v2/me/shipment/checkout` [M-04]

- Corpo `{"orders": ["<id>"]}`; opcionais `gateway` e `redirect` (fluxo de inserir saldo e pagar).
- Exige saldo suficiente na carteira. O formato do erro de saldo insuficiente não é informado (**PENDENTE ME-02**).
- 200: `purchase` com `id`, `protocol` (`PUR-...`), `total`, `discount`, `status` (`paid`), `orders[]` (`released`).
- 422: "Existe uma ou mais orders que já foram pagas."
- A página não diz se a chave da NF-e é validada na compra (**PENDENTE ME-03**).

## Geração e impressão de etiquetas [M-05]

- `POST /api/v2/me/shipment/generate` com `{"orders": ["<id>"]}`, depois da compra; obrigatório antes de imprimir.
- 200: objeto por id: `{"<id>": {"status": true, "message": "Envio gerado com sucesso"}}`.
- 422: `"The given data was invalid."` com `errors` por posição (ex.: id com menos de 36 caracteres).
- Etiqueta gerada vale **20 dias**. Cancelamento só se a transportadora ainda não foi notificada da coleta;
  estorno em até 12 horas depois da conferência de não postagem.
- Erros ligados à nota fiscal na geração: não informados (**PENDENTE ME-03**).
