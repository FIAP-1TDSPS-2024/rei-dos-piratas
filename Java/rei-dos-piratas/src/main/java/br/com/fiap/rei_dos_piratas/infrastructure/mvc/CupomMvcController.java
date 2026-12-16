package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.CupomController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomWebForm;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Painel dos cupons (CUPOM_WRITE). Só delega ao CupomController. */
@Controller
@RequestMapping("/web/cupons")
public class CupomMvcController {

    private static final String LISTA = "redirect:/web/cupons";
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.of("America/Sao_Paulo"));

    private final CupomController controller;

    public CupomMvcController(CupomController controller) {
        this.controller = controller;
    }

    /** Linha da lista com a validade já formatada no fuso da loja. */
    public record LinhaCupom(CupomOutDto cupom, String inicio, String fim) {
        static LinhaCupom de(CupomOutDto cupom) {
            return new LinhaCupom(cupom, formatar(cupom.validoDe()), formatar(cupom.validoAte()));
        }

        private static String formatar(Instant instante) {
            return instante == null ? "" : DATA_HORA.format(instante);
        }
    }

    @GetMapping
    public String lista(Model model, @RequestParam(defaultValue = "0") int pageNumber,
                        @RequestParam(defaultValue = "20") int pageSize) {
        Page<CupomOutDto> pagina = controller.listar(pageNumber, pageSize);
        model.addAttribute("cupons", pagina.pageItems().stream().map(LinhaCupom::de).toList());
        model.addAttribute("pageNumber", pageNumber);
        model.addAttribute("totalPages", pagina.numberOfPages());
        return "cupons";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        if (!model.containsAttribute("cupom")) {
            model.addAttribute("cupom", new CupomWebForm());
        }
        adicionarCatalogo(model);
        return "cupom-form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        CupomOutDto atual;
        try {
            atual = controller.buscar(id);
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
            return LISTA;
        }
        CupomWebForm form = model.containsAttribute("cupom")
                ? (CupomWebForm) model.getAttribute("cupom") : CupomWebForm.fromOutDto(atual);
        form.setUsado(atual.usado());
        form.setUsos(atual.usos());
        form.setAtivo(atual.ativo());
        model.addAttribute("cupom", form);
        model.addAttribute("atual", atual);
        adicionarCatalogo(model);
        return "cupom-form";
    }

    @PostMapping("/salvar")
    public String salvar(@ModelAttribute("cupom") CupomWebForm form, RedirectAttributes redirect) {
        try {
            if (form.getId() == null) {
                controller.criar(form.toInDto(null));
            } else {
                controller.atualizar(form.getId(), form.toInDto(controller.buscar(form.getId())));
            }
        } catch (ValidacaoException e) {
            redirect.addFlashAttribute("cupom", form);
            redirect.addFlashAttribute("errosValidacao", e.getErros());
            return voltarAoFormulario(form);
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("cupom", form);
            redirect.addFlashAttribute("erroGeral", MensagemWeb.de(e));
            return voltarAoFormulario(form);
        }
        redirect.addFlashAttribute("successMessage", "Cupom salvo.");
        return LISTA;
    }

    @PostMapping("/{id}/desativar")
    public String desativar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            controller.desativar(id);
            redirect.addFlashAttribute("successMessage", "Cupom desativado.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return LISTA;
    }

    @PostMapping("/{id}/reativar")
    public String reativar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            controller.reativar(id);
            redirect.addFlashAttribute("successMessage", "Cupom reativado.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return LISTA;
    }

    private void adicionarCatalogo(Model model) {
        CatalogoRegrasCupomOutDto catalogo = controller.catalogo();
        Map<String, String> rotulosCampos = new LinkedHashMap<>();
        catalogo.campos().forEach(campo -> rotulosCampos.put(campo.codigo(), campo.rotulo()));
        Map<String, String> rotulosOperadores = new LinkedHashMap<>();
        catalogo.operadores().forEach(operador -> rotulosOperadores.put(operador.codigo(), operador.rotulo()));
        model.addAttribute("catalogo", catalogo);
        model.addAttribute("rotulosCampos", rotulosCampos);
        model.addAttribute("rotulosOperadores", rotulosOperadores);
        model.addAttribute("camposComOpcoes", catalogo.campos().stream().filter(c -> !c.opcoes().isEmpty()).toList());
    }

    private static String voltarAoFormulario(CupomWebForm form) {
        return form.getId() == null ? "redirect:/web/cupons/novo" : "redirect:/web/cupons/" + form.getId() + "/editar";
    }
}
