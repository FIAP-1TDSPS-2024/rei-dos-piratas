package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.domain.entity.Usuario;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaEmailEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaUsuarioEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaEmailMapper;
import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaClienteEntityRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaEmailEntityRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaFuncionarioEntityRepository;
import org.springframework.transaction.annotation.Transactional;

@Transactional(readOnly = true)
public class EmailRepositoryImpl implements EmailRepository {

    private final JpaEmailEntityRepository repository;
    private final JpaClienteEntityRepository clientes;
    private final JpaFuncionarioEntityRepository funcionarios;

    public EmailRepositoryImpl(JpaEmailEntityRepository repository, JpaClienteEntityRepository clientes,
                               JpaFuncionarioEntityRepository funcionarios) {
        this.repository = repository;
        this.clientes = clientes;
        this.funcionarios = funcionarios;
    }

    @Override
    @Transactional
    public Email salvar(Email email) {
        JpaEmailEntity salvo = repository.save(JpaEmailMapper.toJpaEntity(email, destinatario(email.getDestinatario())));
        return JpaEmailMapper.toEntity(salvo);
    }

    @Override
    public Email findById(Long id) {
        return repository.findById(id).map(JpaEmailMapper::toEntity).orElseThrow();
    }

    /** Cliente e funcionario ficam em tabelas diferentes: o tipo do usuario decide a FK. */
    private JpaUsuarioEntity destinatario(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            throw new RegraDeNegocioException("O destinatário do e-mail precisa estar cadastrado");
        }
        if (usuario instanceof Cliente) {
            return clientes.getReferenceById(usuario.getId());
        }
        if (usuario instanceof Funcionario) {
            return funcionarios.getReferenceById(usuario.getId());
        }
        throw new RegraDeNegocioException("Tipo de destinatário de e-mail não suportado");
    }
}
