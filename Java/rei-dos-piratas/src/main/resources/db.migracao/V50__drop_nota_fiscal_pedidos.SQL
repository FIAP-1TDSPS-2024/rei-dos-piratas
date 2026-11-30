-- V50: A nota fiscal do pedido passou para a tabela NOTAS_FISCAIS (V49). A coluna texto antiga nao era usada
-- (ambiente ainda de desenvolvimento, sem dados a copiar).
ALTER TABLE PEDIDOS DROP COLUMN nota_fiscal;
