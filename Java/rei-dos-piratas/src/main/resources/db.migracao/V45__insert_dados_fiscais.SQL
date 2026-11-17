-- V45: códigos fiscais usados pela loja e o perfil fiscal configurado hoje na Shopee. Idempotente.
-- NCM e CFOP são um recorte (o que a loja vende); as tabelas oficiais completas podem ser importadas depois.
-- CEST fica vazio: livros não têm substituição tributária.

INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 0, 'Nacional', 'Nacional, exceto as indicadas nos códigos 3, 4, 5 e 8' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 0);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 1, 'Estrangeira, importação direta', 'Estrangeira, importação direta, exceto a indicada no código 6' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 1);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 2, 'Estrangeira, adquirida no mercado interno', 'Estrangeira, adquirida no mercado interno, exceto a indicada no código 7' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 2);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 3, 'Nacional, conteúdo de importação acima de 40% até 70%', 'Nacional, mercadoria ou bem com Conteúdo de Importação superior a 40% e inferior ou igual a 70%' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 3);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 4, 'Nacional, processos produtivos básicos', 'Nacional, cuja produção tenha sido feita em conformidade com os processos produtivos básicos de que tratam as legislações citadas nos Ajustes' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 4);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 5, 'Nacional, conteúdo de importação até 40%', 'Nacional, mercadoria ou bem com Conteúdo de Importação inferior ou igual a 40%' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 5);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 6, 'Estrangeira, importação direta, sem similar nacional', 'Estrangeira, importação direta, sem similar nacional, constante em lista da CAMEX e gás natural' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 6);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 7, 'Estrangeira, mercado interno, sem similar nacional', 'Estrangeira, adquirida no mercado interno, sem similar nacional, constante em lista da CAMEX e gás natural' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 7);
INSERT INTO ORIGENS_MERCADORIA (id, nome, descricao) SELECT 8, 'Nacional, conteúdo de importação acima de 70%', 'Nacional, mercadoria ou bem com Conteúdo de Importação superior a 70%' WHERE NOT EXISTS (SELECT 1 FROM ORIGENS_MERCADORIA WHERE id = 8);

INSERT INTO CSOSNS (id, nome, descricao) SELECT 101, 'Tributada com permissão de crédito', 'Tributada pelo Simples Nacional com permissão de crédito' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 101);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 102, 'Tributada sem permissão de crédito', 'Tributada pelo Simples Nacional sem permissão de crédito' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 102);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 103, 'Isenção para faixa de receita bruta', 'Isenção do ICMS no Simples Nacional para faixa de receita bruta' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 103);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 201, 'Com permissão de crédito e com ST', 'Tributada pelo Simples Nacional com permissão de crédito e com cobrança do ICMS por substituição tributária' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 201);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 202, 'Sem permissão de crédito e com ST', 'Tributada pelo Simples Nacional sem permissão de crédito e com cobrança do ICMS por substituição tributária' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 202);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 203, 'Isenção para faixa de receita bruta e com ST', 'Isenção do ICMS no Simples Nacional para faixa de receita bruta e com cobrança do ICMS por substituição tributária' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 203);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 300, 'Imune', 'Imune (ex.: livros, jornais e periódicos, art. 150, VI, "d" da Constituição)' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 300);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 400, 'Não tributada', 'Não tributada pelo Simples Nacional' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 400);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 500, 'ICMS cobrado anteriormente por ST', 'ICMS cobrado anteriormente por substituição tributária (substituído) ou por antecipação' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 500);
INSERT INTO CSOSNS (id, nome, descricao) SELECT 900, 'Outros', 'Outros' WHERE NOT EXISTS (SELECT 1 FROM CSOSNS WHERE id = 900);

INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 1, 'Alíquota básica', 'Operação Tributável com Alíquota Básica' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 1);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 2, 'Alíquota diferenciada', 'Operação Tributável com Alíquota Diferenciada' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 2);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 3, 'Alíquota por unidade de medida', 'Operação Tributável com Alíquota por Unidade de Medida de Produto' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 3);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 4, 'Monofásica, revenda a alíquota zero', 'Operação Tributável Monofásica - Revenda a Alíquota Zero' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 4);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 5, 'Substituição tributária', 'Operação Tributável por Substituição Tributária' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 5);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 6, 'Alíquota zero', 'Operação Tributável a Alíquota Zero' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 6);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 7, 'Isenta', 'Operação Isenta da Contribuição' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 7);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 8, 'Sem incidência', 'Operação sem Incidência da Contribuição' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 8);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 9, 'Suspensão', 'Operação com Suspensão da Contribuição' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 9);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 49, 'Outras operações de saída', 'Outras Operações de Saída' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 49);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 50, 'Crédito: receita tributada no mercado interno', 'Operação com Direito a Crédito - Vinculada Exclusivamente a Receita Tributada no Mercado Interno' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 50);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 51, 'Crédito: receita não tributada no mercado interno', 'Operação com Direito a Crédito - Vinculada Exclusivamente a Receita Não Tributada no Mercado Interno' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 51);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 52, 'Crédito: receita de exportação', 'Operação com Direito a Crédito - Vinculada Exclusivamente a Receita de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 52);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 53, 'Crédito: receitas tributadas e não tributadas no mercado interno', 'Operação com Direito a Crédito - Vinculada a Receitas Tributadas e Não-Tributadas no Mercado Interno' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 53);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 54, 'Crédito: receitas tributadas no mercado interno e de exportação', 'Operação com Direito a Crédito - Vinculada a Receitas Tributadas no Mercado Interno e de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 54);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 55, 'Crédito: receitas não tributadas no mercado interno e de exportação', 'Operação com Direito a Crédito - Vinculada a Receitas Não-Tributadas no Mercado Interno e de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 55);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 56, 'Crédito: receitas tributadas, não tributadas e de exportação', 'Operação com Direito a Crédito - Vinculada a Receitas Tributadas e Não-Tributadas no Mercado Interno, e de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 56);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 60, 'Crédito presumido: receita tributada no mercado interno', 'Crédito Presumido - Operação de Aquisição Vinculada Exclusivamente a Receita Tributada no Mercado Interno' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 60);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 61, 'Crédito presumido: receita não tributada no mercado interno', 'Crédito Presumido - Operação de Aquisição Vinculada Exclusivamente a Receita Não-Tributada no Mercado Interno' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 61);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 62, 'Crédito presumido: receita de exportação', 'Crédito Presumido - Operação de Aquisição Vinculada Exclusivamente a Receita de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 62);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 63, 'Crédito presumido: receitas tributadas e não tributadas no mercado interno', 'Crédito Presumido - Operação de Aquisição Vinculada a Receitas Tributadas e Não-Tributadas no Mercado Interno' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 63);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 64, 'Crédito presumido: receitas tributadas no mercado interno e de exportação', 'Crédito Presumido - Operação de Aquisição Vinculada a Receitas Tributadas no Mercado Interno e de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 64);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 65, 'Crédito presumido: receitas não tributadas no mercado interno e de exportação', 'Crédito Presumido - Operação de Aquisição Vinculada a Receitas Não-Tributadas no Mercado Interno e de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 65);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 66, 'Crédito presumido: receitas tributadas, não tributadas e de exportação', 'Crédito Presumido - Operação de Aquisição Vinculada a Receitas Tributadas e Não-Tributadas no Mercado Interno, e de Exportação' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 66);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 67, 'Crédito presumido: outras operações', 'Crédito Presumido - Outras Operações' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 67);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 70, 'Aquisição sem direito a crédito', 'Operação de Aquisição sem Direito a Crédito' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 70);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 71, 'Aquisição com isenção', 'Operação de Aquisição com Isenção' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 71);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 72, 'Aquisição com suspensão', 'Operação de Aquisição com Suspensão' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 72);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 73, 'Aquisição a alíquota zero', 'Operação de Aquisição a Alíquota Zero' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 73);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 74, 'Aquisição sem incidência', 'Operação de Aquisição sem Incidência da Contribuição' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 74);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 75, 'Aquisição por substituição tributária', 'Operação de Aquisição por Substituição Tributária' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 75);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 98, 'Outras operações de entrada', 'Outras Operações de Entrada' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 98);
INSERT INTO CSTS_PIS_COFINS (id, nome, descricao) SELECT 99, 'Outras operações', 'Outras Operações' WHERE NOT EXISTS (SELECT 1 FROM CSTS_PIS_COFINS WHERE id = 99);

INSERT INTO CFOPS (id, nome, descricao) SELECT 1202, 'Devolução de venda (mesmo estado)', 'Devolução de venda de mercadoria adquirida ou recebida de terceiros' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 1202);
INSERT INTO CFOPS (id, nome, descricao) SELECT 2202, 'Devolução de venda (outro estado)', 'Devolução de venda de mercadoria adquirida ou recebida de terceiros' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 2202);
INSERT INTO CFOPS (id, nome, descricao) SELECT 5101, 'Venda de produção própria (mesmo estado)', 'Venda de produção do estabelecimento' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 5101);
INSERT INTO CFOPS (id, nome, descricao) SELECT 5102, 'Venda de mercadoria de terceiros (mesmo estado)', 'Venda de mercadoria adquirida ou recebida de terceiros' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 5102);
INSERT INTO CFOPS (id, nome, descricao) SELECT 5202, 'Devolução de compra (mesmo estado)', 'Devolução de compra para comercialização' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 5202);
INSERT INTO CFOPS (id, nome, descricao) SELECT 5949, 'Outra saída (mesmo estado)', 'Outra saída de mercadoria ou prestação de serviço não especificado' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 5949);
INSERT INTO CFOPS (id, nome, descricao) SELECT 6101, 'Venda de produção própria (outro estado)', 'Venda de produção do estabelecimento' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 6101);
INSERT INTO CFOPS (id, nome, descricao) SELECT 6102, 'Venda de mercadoria de terceiros (outro estado)', 'Venda de mercadoria adquirida ou recebida de terceiros' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 6102);
INSERT INTO CFOPS (id, nome, descricao) SELECT 6107, 'Venda de produção própria a não contribuinte (outro estado)', 'Venda de produção do estabelecimento, destinada a não contribuinte' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 6107);
INSERT INTO CFOPS (id, nome, descricao) SELECT 6108, 'Venda de mercadoria de terceiros a não contribuinte (outro estado)', 'Venda de mercadoria adquirida ou recebida de terceiros, destinada a não contribuinte' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 6108);
INSERT INTO CFOPS (id, nome, descricao) SELECT 6202, 'Devolução de compra (outro estado)', 'Devolução de compra para comercialização' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 6202);
INSERT INTO CFOPS (id, nome, descricao) SELECT 6949, 'Outra saída (outro estado)', 'Outra saída de mercadoria ou prestação de serviço não especificado' WHERE NOT EXISTS (SELECT 1 FROM CFOPS WHERE id = 6949);

INSERT INTO NCMS (id, nome, descricao) SELECT 49011000, 'Livros em folhas soltas', 'Livros, brochuras e impressos semelhantes, em folhas soltas, mesmo dobradas' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49011000);
INSERT INTO NCMS (id, nome, descricao) SELECT 49019100, 'Dicionários e enciclopédias', 'Dicionários e enciclopédias, mesmo em fascículos' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49019100);
INSERT INTO NCMS (id, nome, descricao) SELECT 49019900, 'Outros livros', 'Outros livros, brochuras e impressos semelhantes' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49019900);
INSERT INTO NCMS (id, nome, descricao) SELECT 49021000, 'Jornais e periódicos (4 ou mais vezes por semana)', 'Jornais e publicações periódicas, impressos, que se publiquem pelo menos quatro vezes por semana' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49021000);
INSERT INTO NCMS (id, nome, descricao) SELECT 49029000, 'Outros jornais e periódicos', 'Outros jornais e publicações periódicas, impressos, mesmo ilustrados ou que contenham publicidade' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49029000);
INSERT INTO NCMS (id, nome, descricao) SELECT 49030000, 'Álbuns ou livros de ilustrações para crianças', 'Álbuns ou livros de ilustrações e álbuns para desenhar ou colorir, para crianças' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49030000);
INSERT INTO NCMS (id, nome, descricao) SELECT 49119100, 'Estampas, gravuras e fotografias', 'Estampas, gravuras e fotografias (ex.: pôsteres)' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 49119100);
INSERT INTO NCMS (id, nome, descricao) SELECT 95030099, 'Outros brinquedos', 'Outros brinquedos (ex.: bonecos e figuras colecionáveis). Validar a classificação com o contador' WHERE NOT EXISTS (SELECT 1 FROM NCMS WHERE id = 95030099);

INSERT INTO UNIDADES_COMERCIAIS (sigla, nome, descricao) SELECT 'UN', 'Unidade', NULL WHERE NOT EXISTS (SELECT 1 FROM UNIDADES_COMERCIAIS WHERE sigla = 'UN');
INSERT INTO UNIDADES_COMERCIAIS (sigla, nome, descricao) SELECT 'PC', 'Peça', NULL WHERE NOT EXISTS (SELECT 1 FROM UNIDADES_COMERCIAIS WHERE sigla = 'PC');
INSERT INTO UNIDADES_COMERCIAIS (sigla, nome, descricao) SELECT 'CX', 'Caixa', NULL WHERE NOT EXISTS (SELECT 1 FROM UNIDADES_COMERCIAIS WHERE sigla = 'CX');
INSERT INTO UNIDADES_COMERCIAIS (sigla, nome, descricao) SELECT 'KIT', 'Kit', NULL WHERE NOT EXISTS (SELECT 1 FROM UNIDADES_COMERCIAIS WHERE sigla = 'KIT');
INSERT INTO UNIDADES_COMERCIAIS (sigla, nome, descricao) SELECT 'PCT', 'Pacote', NULL WHERE NOT EXISTS (SELECT 1 FROM UNIDADES_COMERCIAIS WHERE sigla = 'PCT');
INSERT INTO UNIDADES_COMERCIAIS (sigla, nome, descricao) SELECT 'KG', 'Quilograma', NULL WHERE NOT EXISTS (SELECT 1 FROM UNIDADES_COMERCIAIS WHERE sigla = 'KG');

-- Perfil igual ao cadastro atual da Shopee (PIS/COFINS 49: no Simples o recolhimento é pelo DAS)
INSERT INTO INFORMACOES_FISCAIS (nome, descricao, ncm_id, origem_id, cfop_estadual_id, cfop_interestadual_id,
                                 csosn_id, unidade_id, cst_pis_id, cst_cofins_id, cest_id)
SELECT 'Padrão Shopee', 'Configuração fiscal usada hoje na loja da Shopee. Validar NCM, CSOSN e CFOP com o contador.',
       49030000, 0, 5102, 6102, 102, (SELECT id FROM UNIDADES_COMERCIAIS WHERE sigla = 'UN'), 49, 49, NULL
WHERE NOT EXISTS (SELECT 1 FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee');
