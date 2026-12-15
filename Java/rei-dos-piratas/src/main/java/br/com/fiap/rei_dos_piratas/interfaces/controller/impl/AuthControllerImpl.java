package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.application.service.ConfirmacaoEmailService;
import br.com.fiap.rei_dos_piratas.application.service.RedefinicaoSenhaService;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.usuarios.AuthResponseMapper;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.usuarios.ClienteDtoMapper;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.*;

public class AuthControllerImpl implements AuthController {
    private final AutenticacaoService autenticacao;
    private final br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService usuarioAtual;
    private final ConfirmacaoEmailService confirmacaoEmail;
    private final RedefinicaoSenhaService redefinicaoSenha;

    public AuthControllerImpl(AutenticacaoService autenticacao,
                              br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService usuarioAtual,
                              ConfirmacaoEmailService confirmacaoEmail,
                              RedefinicaoSenhaService redefinicaoSenha) {
        this.redefinicaoSenha = redefinicaoSenha;
        this.autenticacao = autenticacao;
        this.usuarioAtual = usuarioAtual;
        this.confirmacaoEmail = confirmacaoEmail;
    }

    public AuthResponse login(LoginRequest request) {
        return toDto(autenticacao.login(request.email(), request.password()));
    }

    public CadastroResponse cadastrar(ClienteInDto request) {
        confirmacaoEmail.cadastrar(ClienteDtoMapper.toEntity(request));
        return new CadastroResponse(CadastroResponse.MENSAGEM_CONFIRMACAO);
    }

    public void confirmarEmail(String token) {
        confirmacaoEmail.confirmar(token);
    }

    public void reenviarConfirmacao(String email) {
        confirmacaoEmail.reenviar(email);
    }

    public void solicitarRedefinicaoSenha(String email) {
        redefinicaoSenha.solicitar(email);
    }

    public boolean linkRedefinicaoSenhaValido(String token) {
        return redefinicaoSenha.linkValido(token);
    }

    public void redefinirSenha(String token, String senha) {
        redefinicaoSenha.redefinir(token, senha);
    }

    private AuthResponse toDto(AutenticacaoService.Resultado resultado) {
        return AuthResponseMapper.toDto(resultado);
    }

    public AuthResponse renovar(String refreshToken) {
        return toDto(autenticacao.renovar(refreshToken));
    }

    public void logout() { autenticacao.logout(usuarioAtual.sessaoId()); }
}
