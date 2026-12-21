package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaClienteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface JpaClienteEntityRepository extends JpaRepository<JpaClienteEntity, Long> {

    JpaClienteEntity findFirstByCpf(String cpf);

    JpaClienteEntity findFirstByEmail(String email);

    JpaClienteEntity findFirstByUserName(String username);

    JpaClienteEntity findByUserName(String username);

    @Query("SELECT c.id FROM JpaClienteEntity c WHERE c.emailConfirmadoEm IS NULL AND c.dataCadastro < :limite ORDER BY c.id")
    java.util.List<Long> findIdsPendentesCadastradosAntes(@org.springframework.data.repository.query.Param("limite") java.time.LocalDate limite);

    /** Quantos registros de outras tabelas impedem apagar o cliente (pedido, endereço, cartão, cupom, login externo). */
    @Query(nativeQuery = true, value = """
            SELECT (SELECT COUNT(*) FROM PEDIDOS WHERE cliente_id = :id)
                 + (SELECT COUNT(*) FROM ENDERECO WHERE cliente_id = :id)
                 + (SELECT COUNT(*) FROM CARTOES_CLIENTE WHERE cliente_id = :id)
                 + (SELECT COUNT(*) FROM USOS_CUPOM WHERE cliente_id = :id)
                 + (SELECT COUNT(*) FROM CLIENTES_LOGIN_EXTERNO WHERE cliente_id = :id)""")
    long contarVinculos(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM TOKENS_USUARIO WHERE cliente_id = :id")
    void apagarTokens(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM EMAILS WHERE cliente_id = :id")
    void apagarEmails(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM AUTH_SESSOES WHERE tipo_conta = 'CLIENTE' AND usuario_id = :id")
    void apagarSessoes(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM CARRINHO_PRODUTO WHERE carrinho_id = :carrinhoId")
    void apagarItensDoCarrinho(@org.springframework.data.repository.query.Param("carrinhoId") Long carrinhoId);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM CLIENTES WHERE id = :id")
    void apagarCliente(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM CARRINHOS WHERE id = :carrinhoId")
    void apagarCarrinho(@org.springframework.data.repository.query.Param("carrinhoId") Long carrinhoId);
}
