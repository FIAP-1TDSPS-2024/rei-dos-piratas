-- V55: novos tipos de e-mail (acompanhamento, entrega e cancelamento de pedido, devolucao, promocao, recuperacao de senha).
ALTER TABLE EMAILS DROP CONSTRAINT ck_emails_tipo;

ALTER TABLE EMAILS ADD CONSTRAINT ck_emails_tipo CHECK (tipo IN (
    'CONFIRMACAO_EMAIL',
    'CONFIRMACAO_PEDIDO',
    'ACOMPANHAMENTO_PEDIDO',
    'ENTREGA_PEDIDO',
    'CANCELAMENTO_PEDIDO',
    'DEVOLUCAO',
    'CONFIRMACAO_DEVOLUCAO',
    'PROMOCAO',
    'NOTA_FISCAL',
    'RECUPERACAO_SENHA'));
