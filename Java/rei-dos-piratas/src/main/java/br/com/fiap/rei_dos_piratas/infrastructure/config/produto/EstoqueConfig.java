package br.com.fiap.rei_dos_piratas.infrastructure.config.produto;

import br.com.fiap.rei_dos_piratas.application.service.EstoqueService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.impl.EstoqueServiceImpl;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.repository.MovimentacaoEstoqueRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl.MovimentacaoEstoqueRepositoryImpl;
import br.com.fiap.rei_dos_piratas.interfaces.controller.EstoqueController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.EstoqueControllerImpl;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class EstoqueConfig {
    @Bean
    public MovimentacaoEstoqueRepository movimentacaoEstoqueRepository(EntityManager em) {
        return new MovimentacaoEstoqueRepositoryImpl(em);
    }

    @Bean
    public EstoqueService estoqueService(ProdutoRepository produtos, MovimentacaoEstoqueRepository movimentacoes,
                                         UsuarioAtualService usuarioAtual, Validator validator) {
        return new EstoqueServiceImpl(produtos, movimentacoes, usuarioAtual, validator, Clock.systemUTC());
    }

    @Bean
    public EstoqueController estoqueController(EstoqueService service, ProdutoService produtos) {
        return new EstoqueControllerImpl(service, produtos);
    }
}
