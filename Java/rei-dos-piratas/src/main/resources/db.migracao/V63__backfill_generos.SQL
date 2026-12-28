-- V63: cadastra os gêneros das categorias atuais e liga cada produto ao seu. Idempotente.
INSERT INTO GENEROS (codigo, nome)
SELECT novo.codigo, novo.nome
FROM (VALUES
    ('ACAO', 'Ação'),
    ('AVENTURA', 'Aventura'),
    ('COMEDIA', 'Comédia'),
    ('DRAMA', 'Drama'),
    ('FANTASIA', 'Fantasia'),
    ('FICCAO_CIENTIFICA', 'Ficção científica'),
    ('TERROR', 'Terror')
) AS novo(codigo, nome)
WHERE NOT EXISTS (SELECT 1 FROM GENEROS g WHERE g.codigo = novo.codigo);

INSERT INTO PRODUTO_GENERO (produto_id, genero_id)
SELECT p.id, g.id
FROM PRODUTOS p
JOIN GENEROS g ON g.codigo = p.categoria
WHERE NOT EXISTS (SELECT 1 FROM PRODUTO_GENERO pg WHERE pg.produto_id = p.id AND pg.genero_id = g.id);
