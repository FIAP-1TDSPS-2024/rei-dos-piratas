-- V46: cada produto aponta para um perfil fiscal (N produtos : 1 perfil). Fica opcional até o backfill (V47).
ALTER TABLE PRODUTOS ADD COLUMN informacao_fiscal_id BIGINT;
ALTER TABLE PRODUTOS ADD CONSTRAINT fk_produto_informacao_fiscal
    FOREIGN KEY (informacao_fiscal_id) REFERENCES INFORMACOES_FISCAIS(id);
