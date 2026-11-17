-- V47: produtos existentes ficam com o perfil usado hoje na Shopee. Idempotente.
UPDATE PRODUTOS
SET informacao_fiscal_id = (SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee')
WHERE informacao_fiscal_id IS NULL;
