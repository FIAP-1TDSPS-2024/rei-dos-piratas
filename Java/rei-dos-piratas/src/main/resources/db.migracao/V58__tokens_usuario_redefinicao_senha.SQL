-- V58: token de uso unico para redefinir a senha pelo link do e-mail (RECUPERACAO_SENHA).
ALTER TABLE TOKENS_USUARIO DROP CONSTRAINT ck_tokens_usuario_finalidade;

ALTER TABLE TOKENS_USUARIO ADD CONSTRAINT ck_tokens_usuario_finalidade CHECK (finalidade IN (
    'CONFIRMACAO_EMAIL',
    'REDEFINICAO_SENHA'));
