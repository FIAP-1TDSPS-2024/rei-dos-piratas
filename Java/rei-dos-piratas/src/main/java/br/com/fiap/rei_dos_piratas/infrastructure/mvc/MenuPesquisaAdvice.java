package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.thymeleaf.context.LazyContextVariable;

import java.util.List;

/**
 * Gêneros para o menu de filtros do cabeçalho, presente em todas as telas. O carregamento é preguiçoso: só consulta o
 * banco se a tela desenhar o cabeçalho (redirecionamentos, JSON e telas de login não consultam).
 */
@ControllerAdvice(basePackageClasses = MenuPesquisaAdvice.class)
public class MenuPesquisaAdvice {

    private final ObjectProvider<ProdutoController> produtos;

    public MenuPesquisaAdvice(ObjectProvider<ProdutoController> produtos) {
        this.produtos = produtos;
    }

    @ModelAttribute("generosDoMenu")
    public LazyContextVariable<List<GeneroOutDto>> generosDoMenu() {
        return new LazyContextVariable<>() {
            @Override
            protected List<GeneroOutDto> loadValue() {
                ProdutoController controller = produtos.getIfAvailable();
                return controller == null ? List.of() : controller.listarGeneros();
            }
        };
    }
}
