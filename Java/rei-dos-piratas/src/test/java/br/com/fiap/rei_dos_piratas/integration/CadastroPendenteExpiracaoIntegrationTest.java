package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Cadastros com e-mail nunca confirmado: consulta dos antigos e exclusão definitiva. */
@SpringBootTest
@Transactional
class CadastroPendenteExpiracaoIntegrationTest {

    private static final LocalDate LIMITE = LocalDate.of(2026, 12, 14);

    @Autowired EntityManager em;
    @Autowired ClienteRepository clientes;

    void sql(String sql) { em.createNativeQuery(sql).executeUpdate(); }
    void sincronizar() { em.flush(); em.clear(); }

    long contar(String sql) { return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue(); }

    /** Cliente com carrinho próprio; {@code confirmado} preenche o email_confirmado_em. */
    private void cliente(long id, LocalDate cadastro, boolean confirmado) {
        sql("INSERT INTO CARRINHOS (id) VALUES (" + id + ")");
        sql("""
            INSERT INTO CLIENTES (id,user_name,nome_completo,email,senha,usuario_ativo,data_cadastro,
                perfil_id,data_nascimento,sexo,cpf,celular,carrinho_id,email_confirmado_em)
            VALUES (%d,'pendente_%d','Cliente Pendente','pendente%d@example.com','hash',true,DATE '%s',
                (SELECT id FROM PERFIS WHERE nome='CLIENT'),'1990-01-01','F','%011d','11987654321',%d,%s)
            """.formatted(id, id, id, cadastro, 90000000000L + id, id,
                confirmado ? "TIMESTAMP WITH TIME ZONE '2026-12-01 10:00:00+00'" : "NULL"));
    }

    private void tokenEEmailDeConfirmacao(long clienteId) {
        sql("""
            INSERT INTO TOKENS_USUARIO (cliente_id,finalidade,token_hash,criado_em,expira_em)
            VALUES (%d,'CONFIRMACAO_EMAIL','%064d',TIMESTAMP WITH TIME ZONE '2026-12-01 10:00:00+00',
                TIMESTAMP WITH TIME ZONE '2026-12-02 10:00:00+00')
            """.formatted(clienteId, clienteId));
        sql("""
            INSERT INTO EMAILS (cliente_id,endereco_destino,tipo,assunto,texto,anexo)
            VALUES (%d,'pendente%d@example.com','CONFIRMACAO_EMAIL','Confirme seu e-mail','<p>link</p>',false)
            """.formatted(clienteId, clienteId));
    }

    @Test
    void findPendentesTrazSoOsNaoConfirmadosCadastradosAntesDoLimite() {
        cliente(9741, LIMITE.minusDays(1), false);
        cliente(9742, LIMITE, false);
        cliente(9743, LIMITE.minusDays(30), true);
        sincronizar();

        assertThat(clientes.findPendentesCadastradosAntes(LIMITE)).containsExactly(9741L);
    }

    @Test
    void excluirCadastroPendenteApagaClienteCarrinhoLinksEEmails() {
        cliente(9751, LIMITE.minusDays(1), false);
        tokenEEmailDeConfirmacao(9751);
        sql("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
            VALUES (9751,'Produto Pendente','Produto no carrinho','Autor Teste',
                'AVENTURA','https://example.com/manga.jpg',100.00,100.00,10,20,14,2,0.30,'NOVO',1,(SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
            """);
        sql("INSERT INTO CARRINHO_PRODUTO (produto_id,carrinho_id,quantidade,preco_unitario) VALUES (9751,9751,1,100.00)");
        sincronizar();

        boolean apagado = clientes.excluirCadastroPendente(9751L);
        sincronizar();

        assertThat(apagado).isTrue();
        assertThat(contar("SELECT COUNT(*) FROM CLIENTES WHERE id = 9751")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM CARRINHOS WHERE id = 9751")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM CARRINHO_PRODUTO WHERE carrinho_id = 9751")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM TOKENS_USUARIO WHERE cliente_id = 9751")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM EMAILS WHERE cliente_id = 9751")).isZero();
    }

    @Test
    void depoisDeApagadoOMesmoEmailCpfEUsernamePodemSerCadastradosDeNovo() {
        cliente(9761, LIMITE.minusDays(1), false);
        sincronizar();
        clientes.excluirCadastroPendente(9761L);
        sincronizar();

        cliente(9761, LIMITE, false);
        sincronizar();

        assertThat(contar("SELECT COUNT(*) FROM CLIENTES WHERE email = 'pendente9761@example.com'")).isEqualTo(1);
    }

    @Test
    void excluirCadastroPendenteNaoApagaClienteConfirmado() {
        cliente(9771, LIMITE.minusDays(1), true);
        sincronizar();

        assertThat(clientes.excluirCadastroPendente(9771L)).isFalse();
        sincronizar();
        assertThat(contar("SELECT COUNT(*) FROM CLIENTES WHERE id = 9771")).isEqualTo(1);
    }

    @Test
    void excluirCadastroPendenteNaoApagaClienteComEndereco() {
        cliente(9781, LIMITE.minusDays(1), false);
        sql("""
            INSERT INTO ENDERECO (id,numero,cep,logradouro,bairro,endereco_ativo,cidade_id,cliente_id)
            VALUES (9781,100,'01001000','Rua Pendente','Centro',true,(SELECT MIN(id) FROM CIDADES),9781)
            """);
        sincronizar();

        assertThat(clientes.excluirCadastroPendente(9781L)).isFalse();
        sincronizar();
        assertThat(contar("SELECT COUNT(*) FROM CLIENTES WHERE id = 9781")).isEqualTo(1);
    }

    @Test
    void excluirCadastroPendenteDeClienteInexistenteDevolveFalse() {
        assertThat(clientes.excluirCadastroPendente(979999L)).isFalse();
    }
}
