package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalWebForm;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Painel dos perfis fiscais (PRODUTO_WRITE). Só delega ao InformacaoFiscalController. */
@Controller
@RequestMapping("/web/informacoes-fiscais")
public class InformacaoFiscalMvcController {

    private static final String LISTA = "redirect:/web/informacoes-fiscais";

    private final InformacaoFiscalController controller;

    public InformacaoFiscalMvcController(InformacaoFiscalController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String lista(Model model, @RequestParam(defaultValue = "0") int pageNumber,
                        @RequestParam(defaultValue = "20") int pageSize) {
        Page<InformacaoFiscalOutDto> pagina = controller.listAll(pageNumber, pageSize);
        model.addAttribute("perfis", pagina.pageItems());
        model.addAttribute("pageNumber", pageNumber);
        model.addAttribute("totalPages", pagina.numberOfPages());
        return "informacoes-fiscais";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        if (!model.containsAttribute("perfil")) {
            model.addAttribute("perfil", new InformacaoFiscalWebForm());
        }
        model.addAttribute("catalogo", controller.catalogo());
        return "informacao-fiscal-form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        if (!model.containsAttribute("perfil")) {
            model.addAttribute("perfil", InformacaoFiscalWebForm.fromOutDto(controller.findById(id)));
        }
        model.addAttribute("catalogo", controller.catalogo());
        return "informacao-fiscal-form";
    }

    @PostMapping("/salvar")
    public String salvar(@ModelAttribute("perfil") InformacaoFiscalWebForm form, RedirectAttributes redirect) {
        try {
            if (form.getId() == null) {
                controller.create(form.toInDto());
            } else {
                controller.update(form.getId(), form.toInDto());
            }
        } catch (ValidacaoException e) {
            redirect.addFlashAttribute("perfil", form);
            redirect.addFlashAttribute("errosValidacao", e.getErros());
            return voltarAoFormulario(form);
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("perfil", form);
            redirect.addFlashAttribute("erroGeral", MensagemWeb.de(e));
            return voltarAoFormulario(form);
        }
        redirect.addFlashAttribute("successMessage", "Perfil fiscal salvo.");
        return LISTA;
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            controller.delete(id);
            redirect.addFlashAttribute("successMessage", "Perfil fiscal excluído.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return LISTA;
    }

    private static String voltarAoFormulario(InformacaoFiscalWebForm form) {
        return form.getId() == null
                ? "redirect:/web/informacoes-fiscais/novo"
                : "redirect:/web/informacoes-fiscais/" + form.getId() + "/editar";
    }
}
