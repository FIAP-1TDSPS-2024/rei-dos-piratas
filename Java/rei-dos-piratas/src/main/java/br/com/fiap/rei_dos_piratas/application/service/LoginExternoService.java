package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeExterna;

import java.time.Instant;

/**
 * Login por provedor externo (Google). A identidade chega ja verificada pelo adaptador;
 * aqui se decide entre abrir a sessao, pedir os dados do cadastro ou pedir a senha da conta local.
 */
public interface LoginExternoService {

    Resultado entrar(IdentidadeExterna identidade);

    /** Dados do provedor para preencher o formulario da etapa pendente (nao consome o token). */
    IdentidadeExterna consultarPendente(String token, EtapaLoginExterno etapa);

    /** Cria o cliente com os dados informados, o e-mail do provedor e o vinculo, e abre a sessao. */
    AutenticacaoService.Resultado concluirCadastro(String token, Cliente dados);

    /** Prova a posse da conta local com a senha, grava o vinculo e abre a sessao. */
    AutenticacaoService.Resultado confirmarVinculo(String token, String senha);

    sealed interface Resultado {
    }

    record Autenticado(AutenticacaoService.Resultado sessao) implements Resultado {
    }

    /** Falta uma etapa; o token (opaco, uso unico) deve voltar na conclusao. */
    record Pendente(EtapaLoginExterno etapa, String token, Instant expiraEm) implements Resultado {
        @Override
        public String toString() {
            return "Pendente[etapa=" + etapa + ", expiraEm=" + expiraEm + "]";
        }
    }
}
