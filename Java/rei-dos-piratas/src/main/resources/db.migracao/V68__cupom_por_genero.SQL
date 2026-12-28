-- V68: condicao de cupom por qualquer genero do produto (PRODUTO_CATEGORIA continua olhando so o principal).
ALTER TABLE CAMPOS_REGRA_CUPOM DROP CONSTRAINT ck_campos_regra_cupom_tipo_dado;
ALTER TABLE CAMPOS_REGRA_CUPOM ADD CONSTRAINT ck_campos_regra_cupom_tipo_dado
    CHECK (tipo_dado IN ('TEXTO', 'NUMERO', 'DATA', 'BOOLEANO', 'ENUM', 'GENERO'));

INSERT INTO CAMPOS_REGRA_CUPOM (codigo, entidade, rotulo, tipo_dado) VALUES
    ('PRODUTO_GENERO', 'PRODUTO', 'Gênero do produto (qualquer um deles)', 'GENERO');
