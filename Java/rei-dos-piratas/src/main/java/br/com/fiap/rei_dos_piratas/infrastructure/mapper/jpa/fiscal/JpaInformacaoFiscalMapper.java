package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.fiscal;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.*;

import java.util.function.Supplier;

/** Converte perfis e códigos fiscais entre JPA e domínio. */
public final class JpaInformacaoFiscalMapper {

    private JpaInformacaoFiscalMapper() {
    }

    public static Ncm ncm(JpaNcmEntity e) { return e == null ? null : new Ncm(e.getId(), e.getNome(), e.getDescricao()); }
    public static Cest cest(JpaCestEntity e) { return e == null ? null : new Cest(e.getId(), e.getNome(), e.getDescricao()); }
    public static Cfop cfop(JpaCfopEntity e) { return e == null ? null : new Cfop(e.getId(), e.getNome(), e.getDescricao()); }
    public static Csosn csosn(JpaCsosnEntity e) { return e == null ? null : new Csosn(e.getId(), e.getNome(), e.getDescricao()); }
    public static CstPisCofins cst(JpaCstPisCofinsEntity e) {
        return e == null ? null : new CstPisCofins(e.getId(), e.getNome(), e.getDescricao());
    }
    public static OrigemMercadoria origem(JpaOrigemMercadoriaEntity e) {
        return e == null ? null : new OrigemMercadoria(e.getId(), e.getNome(), e.getDescricao());
    }
    public static UnidadeComercial unidade(JpaUnidadeComercialEntity e) {
        return e == null ? null : new UnidadeComercial(e.getId(), e.getSigla(), e.getNome(), e.getDescricao());
    }

    public static InformacaoFiscal toEntity(JpaInformacaoFiscalEntity e) {
        if (e == null) {
            return null;
        }
        return new InformacaoFiscal(e.getId(), e.getNome(), e.getDescricao(), ncm(e.getNcm()), origem(e.getOrigem()),
                cfop(e.getCfopEstadual()), cfop(e.getCfopInterestadual()), csosn(e.getCsosn()), unidade(e.getUnidade()),
                cst(e.getCstPis()), cst(e.getCstCofins()), cest(e.getCest()));
    }

    /** Os códigos vão só pelo id: as tabelas de códigos não são alteradas pelo perfil. */
    public static JpaInformacaoFiscalEntity toJpaEntity(InformacaoFiscal d) {
        if (d == null) {
            return null;
        }
        JpaInformacaoFiscalEntity e = new JpaInformacaoFiscalEntity();
        e.setId(d.getId());
        e.setNome(d.getNome());
        e.setDescricao(d.getDescricao());
        e.setNcm(ref(JpaNcmEntity::new, d.getNcm() == null ? null : d.getNcm().id()));
        e.setOrigem(ref(JpaOrigemMercadoriaEntity::new, d.getOrigem() == null ? null : d.getOrigem().id()));
        e.setCfopEstadual(ref(JpaCfopEntity::new, d.getCfopEstadual() == null ? null : d.getCfopEstadual().id()));
        e.setCfopInterestadual(ref(JpaCfopEntity::new, d.getCfopInterestadual() == null ? null : d.getCfopInterestadual().id()));
        e.setCsosn(ref(JpaCsosnEntity::new, d.getCsosn() == null ? null : d.getCsosn().id()));
        e.setCstPis(ref(JpaCstPisCofinsEntity::new, d.getCstPis() == null ? null : d.getCstPis().id()));
        e.setCstCofins(ref(JpaCstPisCofinsEntity::new, d.getCstCofins() == null ? null : d.getCstCofins().id()));
        e.setCest(ref(JpaCestEntity::new, d.getCest() == null ? null : d.getCest().id()));
        if (d.getUnidade() != null) {
            JpaUnidadeComercialEntity unidade = new JpaUnidadeComercialEntity();
            unidade.setId(d.getUnidade().id());
            e.setUnidade(unidade);
        }
        return e;
    }

    private static <T extends JpaCodigoFiscalEntity> T ref(Supplier<T> novo, Long id) {
        if (id == null) {
            return null;
        }
        T entidade = novo.get();
        entidade.setId(id);
        return entidade;
    }
}
