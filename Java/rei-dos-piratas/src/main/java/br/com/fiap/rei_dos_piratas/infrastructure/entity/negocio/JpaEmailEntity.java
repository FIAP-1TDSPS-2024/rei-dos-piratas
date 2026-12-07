package br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaClienteEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaFuncionarioEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Cliente e funcionario ficam em tabelas separadas: exatamente uma das duas FKs e preenchida (V54). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "EMAILS")
public class JpaEmailEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id")
    private JpaClienteEntity cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funcionario_id")
    private JpaFuncionarioEntity funcionario;

    @Column(nullable = false)
    private String enderecoDestino;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoEmailEnum tipo;

    @Column(nullable = false, length = 150)
    private String assunto;

    @Column(nullable = false, columnDefinition = "text")
    private String texto;

    @Column(nullable = false)
    private boolean anexo;

    @Column(name = "pedido_id")
    private Long pedidoId;

    private LocalDateTime dataEnvio;
}
