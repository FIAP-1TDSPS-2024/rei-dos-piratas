-- V48: todo produto precisa de perfil fiscal (a nota fiscal depende dele).
ALTER TABLE PRODUTOS ALTER COLUMN informacao_fiscal_id SET NOT NULL;
