-- V67: só PostgreSQL (o H2 dos testes não tem pg_trgm; a consulta é a mesma, sem o índice).
-- O índice trigram atende LIKE '%termo%', que um B-tree não atende.
-- O usuário do Flyway precisa de CREATE no banco para ativar a extensão.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX ix_produtos_texto_busca_trgm ON PRODUTOS USING GIN (texto_busca gin_trgm_ops);
CREATE INDEX ix_produtos_autor_busca_trgm ON PRODUTOS USING GIN (autor_busca gin_trgm_ops);
