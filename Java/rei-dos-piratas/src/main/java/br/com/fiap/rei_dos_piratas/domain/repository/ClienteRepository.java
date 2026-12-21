package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Usuario;

public interface ClienteRepository {
    Page<Cliente> listAll(int pageNumber, int pageSize);
    Cliente findById(Long id);
    Cliente create(Cliente cliente);
    Cliente update(Cliente cliente);
    void delete(Long id);
    Cliente findByUsername(String username);
    Cliente findByEmail(String email);

    /** Ids dos clientes com e-mail ainda não confirmado e cadastrados antes de {@code limite}, em ordem de id. */
    java.util.List<Long> findPendentesCadastradosAntes(java.time.LocalDate limite);

    /**
     * Apaga de vez o cadastro que nunca foi confirmado (cliente, carrinho, links e e-mails registrados), liberando
     * e-mail, CPF e username. Não apaga se o e-mail já foi confirmado ou se o cliente tem pedido, endereço, cartão,
     * uso de cupom ou login externo: devolve {@code false}. Exige transação.
     */
    boolean excluirCadastroPendente(Long id);
}
