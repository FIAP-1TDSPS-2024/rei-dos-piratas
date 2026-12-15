package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Pedido do link de redefinicao de senha ("esqueci minha senha"). */
public record RecuperacaoSenhaRequest(
        @NotBlank(message = "Informe o e-mail") @Email(message = "Informe um e-mail válido") String email) {

    @Override
    public String toString() {
        return "RecuperacaoSenhaRequest[]";
    }
}
