-- V57: Clientes cadastrados antes da confirmacao de e-mail (V56) continuam podendo entrar. Idempotente.
UPDATE CLIENTES SET email_confirmado_em = CURRENT_TIMESTAMP WHERE email_confirmado_em IS NULL;
