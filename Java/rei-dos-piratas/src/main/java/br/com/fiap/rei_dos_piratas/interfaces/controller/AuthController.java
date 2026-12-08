package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.CadastroResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.ClienteInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginRequest;

public interface AuthController {
    AuthResponse login(LoginRequest loginRequest);

    /** Cria o cliente pendente e envia o link de confirmacao; nao abre sessao. */
    CadastroResponse cadastrar(ClienteInDto clienteInDto);

    /** Confirma o e-mail pelo token do link (TokenInvalidoException se invalido/expirado/usado). */
    void confirmarEmail(String token);

    /** Reenvia o link de confirmacao, sem revelar se a conta existe. */
    void reenviarConfirmacao(String email);

    AuthResponse renovar(String refreshToken);
    void logout();
}
