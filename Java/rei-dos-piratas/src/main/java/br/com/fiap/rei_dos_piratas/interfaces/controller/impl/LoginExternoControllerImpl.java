package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.LoginExternoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeExterna;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.*;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.usuarios.AuthResponseMapper;

public class LoginExternoControllerImpl implements LoginExternoController {
    private final LoginExternoService service;

    public LoginExternoControllerImpl(LoginExternoService service) {
        this.service = service;
    }

    @Override
    public LoginExternoOutDto entrar(IdentidadeExternaInDto dto) {
        var identidade = new IdentidadeExterna(dto.provedor(), dto.sujeito(), dto.email(), dto.emailVerificado(), dto.nome());
        return switch (service.entrar(identidade)) {
            case LoginExternoService.Autenticado a -> new LoginExternoOutDto(AuthResponseMapper.toDto(a.sessao()), null, null, null);
            case LoginExternoService.Pendente p -> new LoginExternoOutDto(null, p.etapa(), p.token(), p.expiraEm());
        };
    }

    @Override
    public LoginExternoPendenteOutDto consultarCadastro(String token) {
        return pendente(token, EtapaLoginExterno.COMPLETAR_CADASTRO);
    }

    @Override
    public LoginExternoPendenteOutDto consultarVinculo(String token) {
        return pendente(token, EtapaLoginExterno.CONFIRMAR_VINCULO);
    }

    @Override
    public AuthResponse concluirCadastro(String token, CadastroLoginExternoInDto dados) {
        var cliente = new Cliente(dados.userName(), dados.nomeCompleto(), null, null, dados.dataNascimento(),
                dados.sexo(), dados.cpf(), dados.celular());
        return AuthResponseMapper.toDto(service.concluirCadastro(token, cliente));
    }

    @Override
    public AuthResponse confirmarVinculo(String token, String senha) {
        return AuthResponseMapper.toDto(service.confirmarVinculo(token, senha));
    }

    private LoginExternoPendenteOutDto pendente(String token, EtapaLoginExterno etapa) {
        IdentidadeExterna identidade = service.consultarPendente(token, etapa);
        return new LoginExternoPendenteOutDto(identidade.email(), identidade.nome());
    }
}
