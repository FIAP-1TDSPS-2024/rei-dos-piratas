package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.Usuario;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaEmailEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaClienteEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaFuncionarioEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaUsuarioEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.usuarios.JpaClienteMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.usuarios.JpaFuncionarioMapper;

/** Chamar dentro da transacao do repositorio: o destinatario e LAZY. */
public class JpaEmailMapper {

    /**
     * @param destinatario entidade gerenciada do cliente ou do funcionario (o repositorio a busca pelo
     *                     tipo de conta do destinatario do e-mail)
     */
    public static JpaEmailEntity toJpaEntity(Email email, JpaUsuarioEntity destinatario) {
        JpaEmailEntity jpaEmail = new JpaEmailEntity();
        jpaEmail.setId(email.getId());
        if (destinatario instanceof JpaClienteEntity cliente) {
            jpaEmail.setCliente(cliente);
        } else if (destinatario instanceof JpaFuncionarioEntity funcionario) {
            jpaEmail.setFuncionario(funcionario);
        }
        jpaEmail.setEnderecoDestino(email.getEnderecoDestino());
        jpaEmail.setTipo(email.getTipo());
        jpaEmail.setAssunto(email.getAssunto());
        jpaEmail.setTexto(email.getTexto());
        jpaEmail.setAnexo(email.isAnexo());
        jpaEmail.setPedidoId(email.getPedidoId());
        jpaEmail.setDataEnvio(email.getDataEnvio());
        return jpaEmail;
    }

    public static Email toEntity(JpaEmailEntity jpaEmail) {
        Usuario destinatario = jpaEmail.getCliente() != null
                ? JpaClienteMapper.toEntity(jpaEmail.getCliente())
                : JpaFuncionarioMapper.toEntity(jpaEmail.getFuncionario());
        return new Email(
                jpaEmail.getId(),
                destinatario,
                jpaEmail.getEnderecoDestino(),
                jpaEmail.getTipo(),
                jpaEmail.getAssunto(),
                jpaEmail.getTexto(),
                jpaEmail.isAnexo(),
                jpaEmail.getPedidoId(),
                jpaEmail.getDataEnvio()
        );
    }

    private JpaEmailMapper() {
    }
}
