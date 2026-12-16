-- V60: Role de cadastro de cupons, para os perfis de funcionário (ADMIN e USER)
-- Nomes sem prefixo ROLE_ (o código adiciona "ROLE_"), como na V16

INSERT INTO ROLES (nome, descricao)
    SELECT 'CUPOM_WRITE', 'Criação e edição de cupons de desconto'
    WHERE NOT EXISTS (SELECT 1 FROM ROLES WHERE nome = 'CUPOM_WRITE');

INSERT INTO PERFIL_ROLES (perfil_id, role_id)
    SELECT p.id, r.id FROM PERFIS p, ROLES r
    WHERE p.nome IN ('ADMIN', 'USER')
      AND r.nome = 'CUPOM_WRITE'
      AND NOT EXISTS (SELECT 1 FROM PERFIL_ROLES pr WHERE pr.perfil_id = p.id AND pr.role_id = r.id);
