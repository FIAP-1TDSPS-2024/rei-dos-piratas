package br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Perfil fiscal. As tabelas de códigos são pequenas: carregadas junto (EAGER). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "INFORMACOES_FISCAIS")
public class JpaInformacaoFiscalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100, unique = true)
    private String nome;

    @Column(length = 500)
    private String descricao;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "ncm_id")
    private JpaNcmEntity ncm;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "origem_id")
    private JpaOrigemMercadoriaEntity origem;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cfop_estadual_id")
    private JpaCfopEntity cfopEstadual;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cfop_interestadual_id")
    private JpaCfopEntity cfopInterestadual;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "csosn_id")
    private JpaCsosnEntity csosn;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "unidade_id")
    private JpaUnidadeComercialEntity unidade;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cst_pis_id")
    private JpaCstPisCofinsEntity cstPis;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cst_cofins_id")
    private JpaCstPisCofinsEntity cstCofins;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "cest_id")
    private JpaCestEntity cest;
}
