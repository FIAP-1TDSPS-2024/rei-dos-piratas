package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.usuarios.AuthResponseMapper;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.usuarios.ClienteDtoMapper;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.*;

public class AuthControllerImpl implements AuthController {
    private final AutenticacaoService autenticacao;
    private final br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService usuarioAtual;

    public AuthControllerImpl(AutenticacaoService autenticacao,
                              br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService usuarioAtual) {
        this.autenticacao = autenticacao;
        this.usuarioAtual = usuarioAtual;
    }

    public AuthResponse login(LoginRequest request) {
        return toDto(autenticacao.login(request.email(), request.password()));
    }

    public AuthResponse cadastrar(ClienteInDto request) {
        return toDto(autenticacao.cadastrar(ClienteDtoMapper.toEntity(request)));
    }

    private AuthResponse toDto(AutenticacaoService.Resultado resultado) {
        return AuthResponseMapper.toDto(resultado);
    }

    public AuthResponse renovar(String refreshToken) {
        return toDto(autenticacao.renovar(refreshToken));
    }

    public void logout() { autenticacao.logout(usuarioAtual.sessaoId()); }
}
