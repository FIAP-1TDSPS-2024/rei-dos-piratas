-- V70: o banco recusa estoque negativo, venha a gravacao de onde vier. Falha se ja houver valor negativo gravado:
-- confira antes com SELECT id, nome, estoque FROM PRODUTOS WHERE estoque < 0.
ALTER TABLE PRODUTOS ADD CONSTRAINT ck_produtos_estoque CHECK (estoque >= 0);
