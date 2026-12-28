package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import org.springframework.stereotype.Controller;

/**
 * Cadastro de séries no painel. A rota termina em /editar para cair na regra de PRODUTO_WRITE que o SecurityConfig já
 * tem para /web/produtos/{algo}/editar.
 */
@Controller
@RequestMapping("/web/produtos/series/editar")
public class SerieMvcController {

    private final SerieController controller;

    public SerieMvcController(SerieController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String tela(Model model) {
        model.addAttribute("series", controller.listar());
        return "series";
    }

    /** Sem id cadastra; com id renomeia. */
    @PostMapping
    public String salvar(@RequestParam(required = false) Long id, @RequestParam(defaultValue = "") String nome,
                         RedirectAttributes redirect) {
        try {
            if (id == null) {
                controller.cadastrar(nome);
            } else {
                controller.renomear(id, nome);
            }
            redirect.addFlashAttribute("successMessage", "Série salva.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return "redirect:/web/produtos/series/editar";
    }
}
