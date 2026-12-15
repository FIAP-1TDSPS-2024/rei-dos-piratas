package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

import jakarta.validation.constraints.NotBlank;

/** Senha nova com o token do link. A regra da senha (tamanho) e do dominio; aqui so o formato da requisicao. */
public record RedefinicaoSenhaRequest(
        @NotBlank(message = "Informe o link de redefinição") String token,
        @NotBlank(message = "Informe a nova senha") String senha) {

    @Override
    public String toString() {
        return "RedefinicaoSenhaRequest[]";
    }
}
