package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.fiscal;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaNotaFiscalEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaDevolucaoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaPedidoEntity;

/** Converte NotaFiscal ↔ JpaNotaFiscalEntity. Chame dentro da transação do repositório (relações LAZY). */
public class JpaNotaFiscalMapper {

    public static NotaFiscal toEntity(JpaNotaFiscalEntity jpa) {
        if (jpa == null) {
            return null;
        }
        return new NotaFiscal(
                jpa.getId(),
                jpa.isDevolucao(),
                toEntity(jpa.getNotaOriginal()),
                jpa.getChaveIdempotencia(),
                jpa.getIdDocumento(),
                jpa.getStatus(),
                jpa.getNumero(),
                jpa.getSerie(),
                jpa.getChaveAcesso(),
                jpa.getProtocolo(),
                jpa.getCodigoRejeicao(),
                jpa.getMotivoRejeicao(),
                jpa.getChaveXml(),
                jpa.getDataSolicitacao(),
                jpa.getDataAutorizacao(),
                jpa.getDataCancelamento());
    }

    /** Nota de venda, filha do pedido. */
    public static JpaNotaFiscalEntity toJpaEntity(NotaFiscal nota, JpaPedidoEntity pedido) {
        JpaNotaFiscalEntity jpa = toJpa(nota);
        if (jpa != null) {
            jpa.setPedido(pedido);
        }
        return jpa;
    }

    /** Nota de devolução, filha da devolução, com referência (só o id) à nota original. */
    public static JpaNotaFiscalEntity toJpaEntity(NotaFiscal nota, JpaDevolucaoEntity devolucao) {
        JpaNotaFiscalEntity jpa = toJpa(nota);
        if (jpa != null) {
            jpa.setDevolucaoEntity(devolucao);
        }
        return jpa;
    }

    private static JpaNotaFiscalEntity toJpa(NotaFiscal nota) {
        if (nota == null) {
            return null;
        }
        JpaNotaFiscalEntity jpa = new JpaNotaFiscalEntity();
        jpa.setId(nota.getId());
        jpa.setDevolucao(nota.isDevolucao());
        jpa.setNotaOriginal(referencia(nota.getNotaOriginal()));
        jpa.setChaveIdempotencia(nota.getChaveIdempotencia());
        jpa.setIdDocumento(nota.getIdDocumento());
        jpa.setStatus(nota.getStatus());
        jpa.setNumero(nota.getNumero());
        jpa.setSerie(nota.getSerie());
        jpa.setChaveAcesso(nota.getChaveAcesso());
        jpa.setProtocolo(nota.getProtocolo());
        jpa.setCodigoRejeicao(nota.getCodigoRejeicao());
        jpa.setMotivoRejeicao(nota.getMotivoRejeicao());
        jpa.setChaveXml(nota.getChaveXml());
        jpa.setDataSolicitacao(nota.getDataSolicitacao());
        jpa.setDataAutorizacao(nota.getDataAutorizacao());
        jpa.setDataCancelamento(nota.getDataCancelamento());
        return jpa;
    }

    private static JpaNotaFiscalEntity referencia(NotaFiscal nota) {
        if (nota == null) {
            return null;
        }
        JpaNotaFiscalEntity referencia = new JpaNotaFiscalEntity();
        referencia.setId(nota.getId());
        return referencia;
    }

    private JpaNotaFiscalMapper() {}
}
