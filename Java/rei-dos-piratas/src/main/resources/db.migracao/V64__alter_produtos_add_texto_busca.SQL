-- V64: textos da pesquisa, sem acento e em minúsculas. Quem calcula é o domínio (TextoBusca) a cada gravação:
-- texto_busca = nome + descrição; autor_busca = autor.
ALTER TABLE PRODUTOS ADD COLUMN texto_busca VARCHAR(700) DEFAULT '' NOT NULL;
ALTER TABLE PRODUTOS ADD COLUMN autor_busca VARCHAR(100) DEFAULT '' NOT NULL;
