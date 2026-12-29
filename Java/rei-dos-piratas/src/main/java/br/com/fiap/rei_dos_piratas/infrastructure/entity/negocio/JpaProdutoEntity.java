package br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaFuncionarioEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "PRODUTOS")
public class JpaProdutoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150, unique = true)
    private String nome;

    @Column(nullable = false, length = 500)
    private String descricao;

    @Column(nullable = false, length = 100)
    private String autor;

    @Column(nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    private CategoriaEnum categoria;

    @Column(nullable = false)
    private String enderecoImagem;

    @Column(nullable = false)
    private BigDecimal preco;

    @Column(nullable = false)
    private BigDecimal precoOriginal;

    /** Gravado só na criação; depois, só pelos UPDATEs atômicos do repositório. */
    @Column(nullable = false, updatable = false)
    private int estoque;

    private BigDecimal altura;

    private BigDecimal largura;

    private BigDecimal profundidade;

    private BigDecimal peso;

    @Column(nullable = false, length = 255)
    @Enumerated(EnumType.STRING)
    private CondicaoEnum condicao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funcionario_id")
    private JpaFuncionarioEntity funcionario;

    @Column(nullable = false)
    private boolean ativo = true;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "informacao_fiscal_id")
    private br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaInformacaoFiscalEntity informacaoFiscal;

    /** Nome e descrição normalizados para a pesquisa (ver TextoBusca); calculado pelo domínio a cada gravação. */
    @Column(nullable = false, length = 700)
    private String textoBusca;

    @Column(nullable = false, length = 100)
    private String autorBusca;

    /** Set: a atualização do produto (ex.: baixa de estoque) não regrava a relação que não mudou. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "PRODUTO_GENERO",
            joinColumns = @JoinColumn(name = "produto_id"),
            inverseJoinColumns = @JoinColumn(name = "genero_id"))
    @BatchSize(size = 100)
    private Set<JpaGeneroEntity> generos = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "serie_id")
    private JpaSerieEntity serie;

    private Integer numeroVolume;
}
