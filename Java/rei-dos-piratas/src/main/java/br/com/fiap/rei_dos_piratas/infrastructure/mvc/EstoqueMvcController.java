package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.EstoqueController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueFiltroWebForm;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemEstoqueOutDto;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Estoque em massa. A rota termina em /editar para cair na regra de PRODUTO_WRITE que o SecurityConfig já tem para
 * /web/produtos/{algo}/editar; sem o /editar ela ficaria aberta a qualquer conta logada.
 */
@Controller
@PreAuthorize("hasRole('PRODUTO_WRITE')")
@RequestMapping(EstoqueMvcController.TELA)
public class EstoqueMvcController {
    static final String TELA = "/web/produtos/estoque/editar";

    private final EstoqueController controller;
    private final SerieController series;

    public EstoqueMvcController(EstoqueController controller, SerieController series) {
        this.controller = controller;
        this.series = series;
    }

    @GetMapping
    public String tela(Model model, @ModelAttribute("filtroEstoque") EstoqueFiltroWebForm filtro, BindingResult binding,
                       @RequestParam(defaultValue = "0") int pageNumber, @RequestParam(defaultValue = "50") int pageSize) {
        Page<ItemEstoqueOutDto> pagina = new Page<>(0, 0, List.of(), 0L);
        List<String> erros = new ArrayList<>();
        if (binding.hasErrors()) {
            erros.add("Há um filtro com valor inválido. Escolha de novo.");
        } else {
            try {
                pagina = controller.pesquisar(filtro.toFiltro(), pageNumber, pageSize);
            } catch (ValidacaoException e) {
                erros.addAll(e.getErros().values());
            } catch (RegraDeNegocioException e) {
                erros.add(e.getMessage());
            }
        }
        model.addAttribute("errosFiltro", erros);
        model.addAttribute("itens", pagina.pageItems());
        model.addAttribute("pageNumber", pagina.pageNumber());
        model.addAttribute("totalPages", pagina.numberOfPages());
        model.addAttribute("totalItems", pagina.totalItems());
        model.addAttribute("series", series.listar());
        model.addAttribute("urlPesquisa", urlPesquisa(filtro, pageSize));
        return "produtos-estoque";
    }

    /** Reserva para quando o assets/estoque.js não carrega: grava e volta para a mesma página da lista, na linha do produto. */
    @PostMapping
    public String salvar(@ModelAttribute("filtroEstoque") EstoqueFiltroWebForm filtro, BindingResult binding,
                         @RequestParam(defaultValue = "0") int pageNumber, @RequestParam(defaultValue = "50") int pageSize,
                         @RequestParam Long produtoId, @RequestParam(required = false) Integer ajuste,
                         @RequestParam(required = false) String estoque,
                         @RequestParam(required = false) Integer estoqueEsperado, RedirectAttributes redirect) {
        try {
            AjusteEstoqueOutDto resultado = controller.atualizar(mudanca(produtoId, ajuste, estoque, estoqueEsperado));
            redirect.addFlashAttribute("successMessage",
                    "Estoque atualizado: " + resultado.estoqueAnterior() + " → " + resultado.estoque() + ".");
        } catch (NumberFormatException e) {
            redirect.addFlashAttribute("errorMessage", "O estoque deve ser um número inteiro.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return "redirect:" + urlPesquisa(filtro, pageSize) + "&pageNumber=" + pageNumber + "#produto-" + produtoId;
    }

    /** O botão manda a diferença. Se a pessoa digitou outro valor antes de clicar, a diferença vale sobre ele. */
    private static EstoqueInDto mudanca(Long produtoId, Integer ajuste, String estoque, Integer esperado) {
        if (ajuste != null && (estoque == null || esperado == null || estoque.strip().equals(esperado.toString()))) {
            return new EstoqueInDto(produtoId, ajuste, null, null);
        }
        Integer digitado = estoque == null ? null : Integer.valueOf(estoque.strip());
        return new EstoqueInDto(produtoId, null, ajuste == null ? digitado : Math.addExact(digitado, ajuste), esperado);
    }

    /** Usado pelo assets/estoque.js. Erros (400, 409 com o estoque atual) saem pelo GlobalExceptionHandler. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public AjusteEstoqueOutDto salvarPeloScript(@RequestBody EstoqueInDto mudanca) {
        return controller.atualizar(mudanca);
    }

    /** Usado pelo assets/estoque.js para reler o valor quando não sabe se a mudança foi gravada. */
    @GetMapping(params = "produto", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Map<String, Integer> consultar(@RequestParam Long produto) {
        return Map.of("estoque", controller.consultar(produto));
    }

    /** Endereço da pesquisa atual, sem a página, para os links e o formulário manterem os filtros. */
    private static String urlPesquisa(EstoqueFiltroWebForm form, int pageSize) {
        FiltroEstoque filtro = form.toFiltro();
        Map<String, Object> valores = new LinkedHashMap<>();
        valores.put("busca", filtro.produto().busca());
        valores.put("serie", filtro.produto().serie());
        valores.put("condicao", filtro.produto().condicao());
        valores.put("semEstoque", filtro.semEstoque() ? true : null);
        valores.put("desativados", filtro.desativados() ? true : null);
        valores.put("ordenarPor", filtro.ordenarPor());
        valores.put("direcao", filtro.ordenarPor() == null ? null : filtro.direcao());
        valores.put("pageSize", pageSize);
        valores.values().removeIf(java.util.Objects::isNull);
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(TELA);
        valores.keySet().forEach(nome -> url.queryParam(nome, "{" + nome + "}"));
        return url.encode().buildAndExpand(valores).toUriString();
    }
}
