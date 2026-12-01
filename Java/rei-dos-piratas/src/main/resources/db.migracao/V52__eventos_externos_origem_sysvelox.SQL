-- V52: Eventos de NF-e da SysVelox (webhook via SQS) passam pelo registro de idempotencia EVENTOS_EXTERNOS.
ALTER TABLE EVENTOS_EXTERNOS DROP CONSTRAINT ck_eventos_externos_origem;
ALTER TABLE EVENTOS_EXTERNOS ADD CONSTRAINT ck_eventos_externos_origem
    CHECK (origem IN ('ASAAS', 'MELHOR_ENVIO', 'SYSVELOX'));
