package br.com.fiap.rei_dos_piratas.application.service;

/**
 * "Esqueci minha senha" do cliente: link de uso unico por e-mail (60 min) para criar uma senha nova.
 * Funcionario nao usa este fluxo (a senha dele e redefinida por um administrador).
 */
public interface RedefinicaoSenhaService {

    /** Envia o link se houver conta ativa com o e-mail. Mesma resposta (nenhuma) exista ou nao a conta. */
    void solicitar(String email);

    /** Se o link ainda pode ser usado (para a tela mostrar o formulario ou pedir outro link). */
    boolean linkValido(String segredo);

    /** Troca a senha, gasta o link, encerra as sessoes abertas e confirma o e-mail pendente. */
    void redefinir(String segredo, String novaSenha);
}
