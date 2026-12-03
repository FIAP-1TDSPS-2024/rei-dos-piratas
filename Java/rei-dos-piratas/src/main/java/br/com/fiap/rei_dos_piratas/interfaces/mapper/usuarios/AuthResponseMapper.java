package br.com.fiap.rei_dos_piratas.interfaces.mapper.usuarios;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;

public final class AuthResponseMapper {
    private AuthResponseMapper() {
    }

    public static AuthResponse toDto(AutenticacaoService.Resultado resultado) {
        var conta = resultado.conta();
        var cliente = conta.identidade().tipo() == TipoConta.CLIENTE
                ? ClienteDtoMapper.toDto((Cliente) conta.usuario()) : null;
        var funcionario = conta.identidade().tipo() == TipoConta.FUNCIONARIO
                ? FuncionarioDtoMapper.toDto((Funcionario) conta.usuario()) : null;
        return new AuthResponse(
                resultado.token(),
                cliente,
                funcionario,
                conta.usuario()
                        .getPermissoes()
                        .stream()
                        .map(nome -> "ROLE_" + nome)
                        .toList(), resultado.refreshToken(), resultado.refreshExpiraEm());
    }
}
