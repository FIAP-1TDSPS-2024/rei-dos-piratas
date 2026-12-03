package br.com.fiap.rei_dos_piratas.domain.Enum;

/** O que falta para concluir um login externo sem conta vinculada. */
public enum EtapaLoginExterno {
    /** E-mail novo: faltam os dados obrigatorios do cliente. */
    COMPLETAR_CADASTRO,
    /** E-mail de conta local: falta provar a posse com a senha. */
    CONFIRMAR_VINCULO
}
