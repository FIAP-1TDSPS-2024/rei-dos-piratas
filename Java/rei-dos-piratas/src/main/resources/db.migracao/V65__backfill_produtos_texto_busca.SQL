-- V65: preenche os textos da pesquisa dos produtos existentes. Idempotente (só os que estão vazios).
-- TRANSLATE antes de LOWER: em bancos com locale C o LOWER não converte letra acentuada.
UPDATE PRODUTOS
SET texto_busca = LOWER(TRANSLATE(nome || ' ' || descricao,
        'ÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑáàâãäéèêëíìîïóòôõöúùûüçñ',
        'AAAAAEEEEIIIIOOOOOUUUUCNaaaaaeeeeiiiiooooouuuucn'))
WHERE texto_busca = '';

UPDATE PRODUTOS
SET autor_busca = LOWER(TRANSLATE(autor,
        'ÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑáàâãäéèêëíìîïóòôõöúùûüçñ',
        'AAAAAEEEEIIIIOOOOOUUUUCNaaaaaeeeeiiiiooooouuuucn'))
WHERE autor_busca = '';
