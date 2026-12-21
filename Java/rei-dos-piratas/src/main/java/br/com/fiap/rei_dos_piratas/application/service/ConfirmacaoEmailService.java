package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;

/** Cadastro com senha: o cliente nasce pendente e so entra depois de abrir o link enviado por e-mail. */
public interface ConfirmacaoEmailService {

    /**
     * Cria o cliente pendente e envia o link de confirmacao depois do commit, fora de transacao.
     * Falha no envio nao desfaz o cadastro (o cliente pede outro link).
     */
    Cliente cadastrar(Cliente cliente);

    /** Confirma o e-mail pelo segredo do link. Link desconhecido, expirado ou ja usado: TokenInvalidoException. */
    void confirmar(String segredo);

    /**
     * Envia um novo link e invalida os anteriores. Nao revela se a conta existe: e-mail desconhecido,
     * ja confirmado, conta excluida ou pedido a menos de um minuto do ultimo link sao ignorados.
     */
    void reenviar(String email);

    /**
     * Apaga os cadastros com e-mail nunca confirmado feitos antes de {@code limite}, liberando e-mail, CPF e
     * username. Cada cadastro numa transação própria; falha em um não impede os outros. Devolve quantos apagou.
     */
    int expirarCadastrosPendentes(java.time.LocalDate limite);
}
