package br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Inheritance(strategy = InheritanceType.TABLE_PER_CLASS)
public abstract class JpaUsuarioEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Setter
    @Column(nullable = false, length = 30, unique = true)
    private String userName;

    @Setter
    @Column(nullable = false, length = 50)
    private String nomeCompleto;

    @Setter
    @Column(nullable = false, length = 40, unique = true)
    private String email;

    /** Nula para cliente que entra so pelo Google (V53). */
    @Setter
    @Column
    private String senha;

    @Setter
    @Column(nullable = false)
    private boolean usuarioAtivo;

    @Setter
    @Column(nullable = false)
    private LocalDate dataCadastro;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "perfil_id")
    private JpaPerfilEntity perfil;
}
