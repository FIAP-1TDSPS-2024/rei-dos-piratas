package br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "AUTH_LOGIN_EXTERNO_PENDENTE")
@Getter
@Setter
@NoArgsConstructor
public class JpaLoginExternoPendenteEntity {
    @Id private UUID id;
    @Enumerated(EnumType.STRING)
    @Column(name = "etapa", nullable = false, length = 30) private EtapaLoginExterno etapa;
    @Enumerated(EnumType.STRING)
    @Column(name = "provedor", nullable = false, length = 20) private ProvedorIdentidade provedor;
    @Column(name = "sujeito", nullable = false) private String sujeito;
    @Column(name = "email", nullable = false) private String email;
    @Column(name = "email_verificado", nullable = false) private boolean emailVerificado;
    @Column(name = "nome") private String nome;
    @Column(name = "token_hash", nullable = false, length = 64, unique = true) private String tokenHash;
    @Column(name = "criado_em", nullable = false) private Instant criadoEm;
    @Column(name = "expira_em", nullable = false) private Instant expiraEm;
}
