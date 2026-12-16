-- V61: Descontos de cupom no pedido e nos itens
-- valor_frete continua sendo o frete cheio; o total já é líquido (itens + frete - descontos)

ALTER TABLE PEDIDOS ADD COLUMN cupom_id BIGINT;
ALTER TABLE PEDIDOS ADD COLUMN desconto_itens NUMERIC(10, 2) DEFAULT 0 NOT NULL;
ALTER TABLE PEDIDOS ADD COLUMN desconto_frete NUMERIC(10, 2) DEFAULT 0 NOT NULL;
ALTER TABLE PEDIDOS ADD CONSTRAINT fk_pedidos_cupom FOREIGN KEY (cupom_id) REFERENCES CUPONS (id);
ALTER TABLE PEDIDOS ADD CONSTRAINT ck_pedidos_descontos CHECK (desconto_itens >= 0 AND desconto_frete >= 0);
CREATE INDEX idx_pedidos_cupom ON PEDIDOS (cupom_id);

ALTER TABLE PEDIDO_PRODUTO ADD COLUMN valor_desconto NUMERIC(12, 2) DEFAULT 0 NOT NULL;
ALTER TABLE PEDIDO_PRODUTO ADD CONSTRAINT ck_pedido_produto_desconto CHECK (valor_desconto >= 0);
