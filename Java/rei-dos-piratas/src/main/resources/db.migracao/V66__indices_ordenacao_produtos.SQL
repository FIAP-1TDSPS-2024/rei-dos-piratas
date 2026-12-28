-- V66: ordenação e faixa de preço da vitrine. "ativo" vem primeiro porque a pesquisa só traz ativos;
-- "id" fecha o desempate usado na paginação.
CREATE INDEX ix_produtos_ativo_preco ON PRODUTOS (ativo, preco, id);
CREATE INDEX ix_produtos_ativo_autor ON PRODUTOS (ativo, autor_busca, id);
CREATE INDEX ix_produtos_ativo_categoria ON PRODUTOS (ativo, categoria, id);
