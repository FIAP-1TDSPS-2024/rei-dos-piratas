package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.infrastructure.security.CustomUserDetails;
import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoFiltroWebForm;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoWebForm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Controller MVC (Thymeleaf) para as páginas web de produto.
 * Reutiliza o ProdutoController já existente — sem duplicação de lógica.
 * Autenticação: mesmo JWT da API, lido do cookie "jwt_token" pelo JwtAuthenticationFilter.
 * Validação: delegada ao ProdutoServiceImpl via Produto domain entity — sem @Valid no form.
 */
@Slf4j
@Controller
@RequestMapping("/web/produtos")
public class ProdutoMvcController {

    private final ProdutoController controller;
    private final br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController informacoesFiscais;
    private final SerieController series;

    public ProdutoMvcController(ProdutoController controller,
                                br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController informacoesFiscais,
                                SerieController series) {
        this.controller = controller;
        this.informacoesFiscais = informacoesFiscais;
        this.series = series;
    }

    @GetMapping
    public String listAll(Model model,
                          @ModelAttribute("filtro") ProdutoFiltroWebForm filtro,
                          BindingResult binding,
                          @RequestParam(defaultValue = "0") int pageNumber,
                          @RequestParam(defaultValue = "10") int pageSize) {
        if (filtro.getSerie() != null) {
            series.listar().stream().filter(serie -> serie.id().equals(filtro.getSerie())).findFirst()
                    .ifPresent(serie -> model.addAttribute("serieFiltrada", serie));
        }
        boolean pesquisou = pesquisar(model, filtro, binding,
                criterios -> controller.pesquisar(criterios, pageNumber, pageSize));
        if (pesquisou && ((List<?>) model.getAttribute("produtos")).isEmpty() && !filtro.isFiltrando()) {
            return "produtos-vazio";
        }
        model.addAttribute("urlPesquisa", urlPesquisa("/web/produtos", filtro.toFiltro(), pageSize));
        return "produtos";
    }

    @GetMapping("/desativados")
    public String desativados(Model model,
                              @ModelAttribute("filtroDesativados") ProdutoFiltroWebForm filtro,
                              BindingResult binding,
                              @RequestParam(defaultValue = "0") int pageNumber,
                              @RequestParam(defaultValue = "10") int pageSize) {
        pesquisar(model, filtro, binding, criterios -> controller.listarDesativados(criterios, pageNumber, pageSize));
        model.addAttribute("urlPesquisa", urlPesquisa("/web/produtos/desativados", filtro.toFiltro(), pageSize));
        return "produtos-desativados";
    }

    /** Faz a pesquisa e preenche o modelo. Devolve false se o filtro foi recusado (a tela mostra os erros). */
    private boolean pesquisar(Model model, ProdutoFiltroWebForm filtro, BindingResult binding,
                              Function<FiltroProduto, ResultadoPesquisa<ProdutoOutDto>> pesquisa) {
        ResultadoPesquisa<ProdutoOutDto> resultado = null;
        List<String> errosFiltro = new ArrayList<>();
        if (!binding.hasErrors()) {
            try {
                resultado = pesquisa.apply(filtro.toFiltro());
            } catch (ValidacaoException e) {
                errosFiltro.addAll(e.getErros().values());
            } catch (RegraDeNegocioException e) {
                errosFiltro.add(e.getMessage());
            }
        }
        Page<ProdutoOutDto> page = resultado == null ? new Page<>(0, 0, List.of(), 0L) : resultado.pagina();
        // Texto num campo de preço, ordenação que não existe: só o nome do campo, sem repetir o valor
        model.addAttribute("camposInvalidos", binding.getFieldErrors().stream().map(FieldError::getField).distinct().toList());
        model.addAttribute("errosFiltro", errosFiltro);
        model.addAttribute("aproximada", resultado != null && resultado.aproximada());
        model.addAttribute("produtos", page.pageItems());
        model.addAttribute("pageNumber", page.pageNumber());
        model.addAttribute("totalPages", page.numberOfPages());
        model.addAttribute("totalItems", page.totalItems());
        return resultado != null;
    }

    /** Endereço da pesquisa atual, sem a página, para os links da paginação manterem os filtros. */
    private static String urlPesquisa(String caminho, FiltroProduto filtro, int pageSize) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(caminho);
        List<Object> valores = new ArrayList<>();
        BiConsumer<String, Object> parametro = (nome, valor) -> {
            if (valor != null) {
                url.queryParam(nome, "{v" + valores.size() + "}");
                valores.add(valor);
            }
        };
        parametro.accept("busca", filtro.busca());
        parametro.accept("autor", filtro.autor());
        parametro.accept("serie", filtro.serie());
        filtro.generos().forEach(genero -> parametro.accept("genero", genero));
        parametro.accept("precoMin", filtro.precoMin());
        parametro.accept("precoMax", filtro.precoMax());
        parametro.accept("condicao", filtro.condicao());
        parametro.accept("emPromocao", filtro.emPromocao() ? true : null);
        parametro.accept("emEstoque", filtro.emEstoque() ? true : null);
        parametro.accept("ordenarPor", filtro.ordenarPor());
        parametro.accept("direcao", filtro.ordenarPor() == null ? null : filtro.direcao());
        parametro.accept("pageSize", pageSize);
        return url.encode().buildAndExpand(valores.toArray()).toUriString();
    }

    @PostMapping("/{id}/reativar")
    public String reativar(@PathVariable Long id, RedirectAttributes redirectAttrs) {
        try {
            controller.reativar(id);
            redirectAttrs.addFlashAttribute("successMessage", "Produto reativado. Ele voltou para a loja.");
        } catch (RuntimeException e) {
            redirectAttrs.addFlashAttribute("errorMessage", MensagemWeb.de(e));
        }
        return "redirect:/web/produtos/desativados";
    }

    @GetMapping("/{id}")
    public String findById(Model model, @PathVariable Long id) {
        ProdutoOutDto produto = controller.findById(id);
        model.addAttribute("produto", ProdutoWebForm.fromOutDto(produto));
        return "produto-detalhes";
    }

    @GetMapping("/novo")
    public String novoForm(Model model) {
        if (!model.containsAttribute("produto")) {
            model.addAttribute("produto", new ProdutoWebForm());
        }
        model.addAttribute("generos", controller.listarGeneros());
        model.addAttribute("series", series.listar());
        model.addAttribute("perfisFiscais", informacoesFiscais.listarTodos());
        return "produto-form";
    }

    @GetMapping("/{id}/editar")
    public String editarForm(Model model, @PathVariable Long id) {
        if (!model.containsAttribute("produto")) {
            ProdutoOutDto produto = controller.findById(id);
            model.addAttribute("produto", ProdutoWebForm.fromOutDto(produto));
        }
        model.addAttribute("generos", controller.listarGeneros());
        model.addAttribute("series", series.listar());
        model.addAttribute("perfisFiscais", informacoesFiscais.listarTodos());
        return "produto-form";
    }

    /**
     * URL pré-assinada para o formulário enviar a imagem direto ao S3 (JSON). Erros (formato não
     * suportado, armazenamento fora) saem pelo GlobalExceptionHandler com a mensagem para o usuário.
     */
    @PostMapping(value = "/imagem/upload-url", produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    @org.springframework.web.bind.annotation.ResponseBody
    public br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoOutDto urlDeUpload(
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
            br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoInDto pedido) {
        return controller.gerarUrlPreAssinadaUpload(pedido.contentType());
    }

    @PostMapping("/save")
    public String save(@ModelAttribute("produto") ProdutoWebForm form,
                       @AuthenticationPrincipal CustomUserDetails userDetails,
                       RedirectAttributes redirectAttrs) {

        // Funcionario vem do contexto de segurança — nunca do cliente
        form.setFuncionarioId(userDetails.getId());

        try {
            if (form.getId() == null) {
                controller.create(form.toInDto());
            } else {
                controller.update(form.toInDto());
            }
        } catch (ValidacaoException e) {
            // Devolve ao formulário com os erros de campo vindos da entidade de domínio
            redirectAttrs.addFlashAttribute("produto", form);
            redirectAttrs.addFlashAttribute("errosValidacao", e.getErros());
            return form.getId() == null
                    ? "redirect:/web/produtos/novo"
                    : "redirect:/web/produtos/" + form.getId() + "/editar";
        } catch (RuntimeException e) {
            // Erro de domínio (ex.: imagem não enviada, armazenamento fora) mostra a própria mensagem;
            // qualquer outro vira mensagem genérica e vai para o log (MensagemWeb)
            redirectAttrs.addFlashAttribute("produto", form);
            redirectAttrs.addFlashAttribute("erroGeral", MensagemWeb.de(e));
            return form.getId() == null
                    ? "redirect:/web/produtos/novo"
                    : "redirect:/web/produtos/" + form.getId() + "/editar";
        }

        redirectAttrs.addFlashAttribute("successMessage", "Produto salvo com sucesso!");
        return "redirect:/web/produtos";
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id, RedirectAttributes redirectAttrs) {
        try {
            controller.delete(id);
            redirectAttrs.addFlashAttribute("successMessage", "Produto desativado. Os pedidos que já o têm não mudam.");
        } catch (Exception e) {
            log.error("Erro ao excluir produto id={}", id, e);
            redirectAttrs.addFlashAttribute("errorMessage", "Não foi possível desativar o produto.");
        }
        return "redirect:/web/produtos";
    }
}
