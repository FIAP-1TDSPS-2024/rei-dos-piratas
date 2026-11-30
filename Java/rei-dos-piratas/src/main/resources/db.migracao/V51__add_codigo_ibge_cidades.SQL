-- V51: Codigo do municipio no IBGE (7 digitos), exigido no endereco do destinatario da NF-e.
-- Vem do ViaCEP ao salvar um endereco; cidades ja gravadas recebem o codigo no proximo endereco salvo nelas.
ALTER TABLE CIDADES ADD COLUMN codigo_ibge VARCHAR(7);
