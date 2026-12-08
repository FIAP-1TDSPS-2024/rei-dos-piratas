package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.usuarios;

import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.VinculoLoginExterno;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaVinculoLoginExterno;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaCarrinhoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaClienteEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaPerfilEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaCarrinhoMapper;

public class JpaClienteMapper {

    public static JpaClienteEntity toJpaEntity(Cliente cliente, JpaCarrinhoEntity jpaCarrinho) {
        if (cliente == null) return null;
        JpaClienteEntity clienteJpa = new JpaClienteEntity(
                cliente.getId(),
                cliente.getUsername(),
                cliente.getNomeCompleto(),
                cliente.getEmail(),
                cliente.getSenha(),
                cliente.isUsuarioAtivo(),
                cliente.getDataCadastro(),
                JpaPerfilMapper.toJpaEntityWithoutRoles(cliente.getPerfil()),
                cliente.getDataNascimento(),
                cliente.getSexo(),
                cliente.getCpf(),
                cliente.getCelular(),
                jpaCarrinho
        );
        clienteJpa.setIdCobranca(cliente.getIdCobranca());
        clienteJpa.setEmailConfirmadoEm(cliente.getEmailConfirmadoEm());
        copiarVinculos(cliente, clienteJpa);

        clienteJpa.getCarrinho().setCliente(clienteJpa);

        return clienteJpa;
    }

    public static JpaClienteEntity toJpaEntity(Cliente cliente, JpaCarrinhoEntity jpaCarrinho, JpaPerfilEntity jpaPerfil) {
        if (cliente == null) return null;
        JpaClienteEntity clienteJpa = new JpaClienteEntity(
                cliente.getId(),
                cliente.getUsername(),
                cliente.getNomeCompleto(),
                cliente.getEmail(),
                cliente.getSenha(),
                cliente.isUsuarioAtivo(),
                cliente.getDataCadastro(),
                jpaPerfil,
                cliente.getDataNascimento(),
                cliente.getSexo(),
                cliente.getCpf(),
                cliente.getCelular(),
                jpaCarrinho
        );
        clienteJpa.setIdCobranca(cliente.getIdCobranca());
        clienteJpa.setEmailConfirmadoEm(cliente.getEmailConfirmadoEm());
        copiarVinculos(cliente, clienteJpa);

        clienteJpa.getCarrinho().setCliente(clienteJpa);

        return clienteJpa;
    }

    public static Cliente toEntity(JpaClienteEntity jpaCliente) {
        if (jpaCliente == null) return null;
        Cliente cliente = new Cliente(
                jpaCliente.getId(),
                jpaCliente.getUserName(),
                jpaCliente.getNomeCompleto(),
                jpaCliente.getEmail(),
                jpaCliente.getSenha(),
                jpaCliente.isUsuarioAtivo(),
                jpaCliente.getDataCadastro(),
                JpaPerfilMapper.toEntity(jpaCliente.getPerfil()),
                jpaCliente.getDataNascimento(),
                jpaCliente.getSexo(),
                jpaCliente.getCpf(),
                jpaCliente.getCelular(),
                JpaCarrinhoMapper.toEntity(jpaCliente.getCarrinho())
        );
        cliente.setIdCobranca(jpaCliente.getIdCobranca());
        cliente.setEmailConfirmadoEm(jpaCliente.getEmailConfirmadoEm());
        cliente.setVinculos(jpaCliente.getVinculos().stream()
                .map(v -> new VinculoLoginExterno(v.getProvedor(), v.getSujeito()))
                .sorted(Comparator.comparing(VinculoLoginExterno::provedor))
                .toList());
        return cliente;
    }

    /** Sincroniza os vinculos da entidade (gerenciada ou nova) com os do dominio, sem trocar a colecao. */
    public static void copiarVinculos(Cliente cliente, JpaClienteEntity clienteJpa) {
        Set<JpaVinculoLoginExterno> vinculos = cliente.getVinculos().stream()
                .map(v -> new JpaVinculoLoginExterno(v.provedor(), v.sujeito()))
                .collect(Collectors.toSet());
        clienteJpa.getVinculos().retainAll(vinculos);
        clienteJpa.getVinculos().addAll(vinculos);
    }

    private JpaClienteMapper() {
    }
}
