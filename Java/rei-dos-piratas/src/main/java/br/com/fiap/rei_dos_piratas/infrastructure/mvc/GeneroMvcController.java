package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import br.com.fiap.rei_dos_piratas.interfaces.controller.GeneroController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import org.springframework.stereotype.Controller;

/**
 * Cadastro de gêneros no painel. A rota termina em /editar para cair na regra de PRODUTO_WRITE que o SecurityConfig já
 * tem para /web/produtos/{algo}/editar.
 */
@Controller
@RequestMapping("/web/produtos/generos/editar")
public class GeneroMvcController {

    private final GeneroController controller;
    private final ProdutoController produtos;

    public GeneroMvcController(GeneroController controller, ProdutoController produtos) {
        this.controller = controller;
        this.produtos = produtos;
    }

    @GetMapping
    public String tela(Model model) {
        model.addAttribute("generos", produtos.listarGeneros());
        return "generos";
    }

    /** Sem código cadastra; com código renomeia. */
    @PostMapping
    public String salvar(@RequestParam(required = false) String codigo, @RequestParam(defaultValue = "") String nome,
                         RedirectAttributes redirect) {
        try {
            if (codigo == null || codigo.isBlank()) {
                controller.cadastrar(nome);
            } else {
                controller.renomear(codigo, nome);
            }
            redirect.addFlashAttribute("successMessage", "Gênero salvo.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return "redirect:/web/produtos/generos/editar";
    }
}
