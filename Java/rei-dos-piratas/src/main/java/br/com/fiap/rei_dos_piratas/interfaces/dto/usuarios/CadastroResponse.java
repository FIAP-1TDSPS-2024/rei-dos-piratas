package br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios;

/** Resposta do cadastro com senha: sem tokens, porque a sessao so abre depois de confirmar o e-mail. */
public record CadastroResponse(String mensagem) {
    public static final String MENSAGEM_CONFIRMACAO =
            "Cadastro realizado. Enviamos um link de confirmação para o seu e-mail.";
}
