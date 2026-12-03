package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;

/**
 * Identidade confirmada por um provedor externo (ex.: Google): o "sub" identifica a conta no provedor,
 * o e-mail serve so para achar uma conta local e preencher o cadastro.
 */
public record IdentidadeExterna(ProvedorIdentidade provedor, String sujeito, String email,
                                boolean emailVerificado, String nome) {

    public IdentidadeExterna {
        if (provedor == null || sujeito == null || sujeito.isBlank() || email == null || email.isBlank()) {
            throw new CredenciaisInvalidasException();
        }
        email = Usuario.normalizarEmail(email);
    }

    /** Sem e-mail verificado pelo provedor nao ha como saber se a pessoa e dona do endereco. */
    public void exigirEmailVerificado() {
        if (!emailVerificado) {
            throw new CredenciaisInvalidasException();
        }
    }

    public VinculoLoginExterno vinculo() {
        return new VinculoLoginExterno(provedor, sujeito);
    }

    @Override
    public String toString() {
        return "IdentidadeExterna[provedor=" + provedor + ", emailVerificado=" + emailVerificado + "]";
    }
}
