package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Pedido de novo link de confirmacao. A resposta e a mesma exista ou nao a conta. */
public record ReenvioConfirmacaoRequest(
        @NotBlank(message = "Informe o e-mail") @Email(message = "Informe um e-mail válido") String email) {

    @Override
    public String toString() {
        return "ReenvioConfirmacaoRequest[]";
    }
}
