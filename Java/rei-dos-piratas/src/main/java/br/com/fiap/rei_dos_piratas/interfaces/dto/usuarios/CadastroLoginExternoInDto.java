package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;

import java.time.LocalDate;

/** Dados que o Google nao fornece. E-mail vem do provedor e nao ha senha. Validacao no dominio. */
public record CadastroLoginExternoInDto(String userName, String nomeCompleto, LocalDate dataNascimento,
                                        SexoEnum sexo, String cpf, String celular) {
}
