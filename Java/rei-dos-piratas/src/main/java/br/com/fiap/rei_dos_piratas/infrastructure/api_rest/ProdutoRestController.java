package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SugestaoPesquisaOutDto;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoProdutoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UrlPreassinadaOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoOutDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Produtos", description = "Operações para consulta e inserção de produtos")
@RestController
@RequestMapping("/produtos")
public class ProdutoRestController {

    /** Presente quando nada tinha o texto pedido e a lista traz grafias parecidas. */
    private static final String BUSCA_APROXIMADA = "X-Busca-Aproximada";

    private final ProdutoController controller;

    public ProdutoRestController(ProdutoController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Pesquisar produtos", description = "Produtos ativos da loja, paginados. Todos os filtros são "
            + "opcionais e se combinam; sem nenhum, lista todos na ordem de cadastro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista retornada. O cabeçalho X-Busca-Aproximada: true avisa que nada "
                    + "tinha o texto pedido e a lista traz grafias parecidas"),
            @ApiResponse(responseCode = "204", description = "Nenhum produto encontrado"),
            @ApiResponse(responseCode = "400", description = "Filtro, ordenação ou paginação inválidos")
    })
    @GetMapping
    public ResponseEntity<Page<ProdutoOutDto>> pesquisar(
            @Parameter(description = "Palavras do nome ou da descrição (2 a 100 caracteres), sem diferenciar acento ou maiúscula")
            @RequestParam(name = "busca", required = false) String busca,
            @Parameter(description = "Trecho do nome do autor")
            @RequestParam(name = "autor", required = false) String autor,
            @Parameter(description = "Código do gênero (ver GET /produtos/generos); repita o parâmetro para aceitar qualquer um de vários")
            @RequestParam(name = "genero", required = false) List<String> genero,
            @Parameter(description = "Id da série (ver GET /produtos/series); sem ordenarPor, os volumes vêm em ordem")
            @RequestParam(name = "serie", required = false) Long serie,
            @RequestParam(name = "precoMin", required = false) BigDecimal precoMin,
            @RequestParam(name = "precoMax", required = false) BigDecimal precoMax,
            @RequestParam(name = "condicao", required = false) CondicaoEnum condicao,
            @Parameter(description = "Só com preço original acima do preço cobrado")
            @RequestParam(name = "emPromocao", required = false, defaultValue = "false") boolean emPromocao,
            @RequestParam(name = "emEstoque", required = false, defaultValue = "false") boolean emEstoque,
            @Parameter(description = "GENERO ordena pelo gênero principal")
            @RequestParam(name = "ordenarPor", required = false) OrdenacaoProdutoEnum ordenarPor,
            @RequestParam(name = "direcao", required = false) DirecaoOrdenacaoEnum direcao,
            @Parameter(description = "Itens por página; acima de 100 vale 100")
            @RequestParam(name = "pageSize", required = false, defaultValue = "10") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber) {

        FiltroProduto filtro = new FiltroProduto(busca, autor, genero, precoMin, precoMax, condicao, emPromocao, emEstoque,
                ordenarPor, direcao, serie);
        return resposta(this.controller.pesquisar(filtro, pageNumber, pageSize));
    }

    private static ResponseEntity<Page<ProdutoOutDto>> resposta(ResultadoPesquisa<ProdutoOutDto> resultado) {
        if (resultado.pagina().numberOfPages() == 0) {
            return ResponseEntity.noContent().build();
        }
        ResponseEntity.BodyBuilder resposta = ResponseEntity.ok();
        if (resultado.aproximada()) {
            resposta.header(BUSCA_APROXIMADA, "true");
        }
        return resposta.body(resultado.pagina());
    }

    @Operation(summary = "Sugerir autores", description = "Até 10 autores de produtos ativos cujo nome contém o texto "
            + "(2 letras ou mais), para completar a digitação")
    @ApiResponse(responseCode = "200", description = "Nomes em ordem alfabética; vazio se não houver")
    @GetMapping("/autores")
    public ResponseEntity<List<String>> sugerirAutores(@RequestParam(name = "busca", required = false) String busca) {
        return ResponseEntity.ok(this.controller.sugerirAutores(busca));
    }

    @Operation(summary = "Sugerir títulos", description = "Até 8 sugestões com todas as palavras no nome (2 letras ou mais), para "
            + "completar a barra de pesquisa: primeiro as séries com produto ativo, depois os produtos ativos fora delas. "
            + "Os que começam pelo texto vêm antes")
    @ApiResponse(responseCode = "200", description = "tipo (SERIE ou PRODUTO), id e nome de cada sugestão; vazio se não houver")
    @GetMapping("/sugestoes")
    public ResponseEntity<List<SugestaoPesquisaOutDto>> sugerirTitulos(@RequestParam(name = "busca", required = false) String busca) {
        return ResponseEntity.ok(this.controller.sugerirTitulos(busca));
    }

    @Operation(summary = "Listar os gêneros de produto", description = "Código (para enviar) e nome (para exibir)")
    @ApiResponse(responseCode = "200", description = "Gêneros cadastrados")
    @GetMapping("/generos")
    public ResponseEntity<List<GeneroOutDto>> listarGeneros() {
        return ResponseEntity.ok(this.controller.listarGeneros());
    }

    @Operation(summary = "Buscar produto por id", description = "Retorna um produto pelo id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produto encontrado"),
            @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProdutoOutDto> findById(@PathVariable("id") Long id) {
        ProdutoOutDto produto = this.controller.findById(id);
        return ResponseEntity.ok(produto);
    }

    @Operation(summary = "Gerar URL pré-assinada para visualizar a imagem")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "URL pré-assinada gerada"),
            @ApiResponse(responseCode = "400", description = "Key ausente ou fora das imagens de produto"),
            @ApiResponse(responseCode = "502", description = "Armazenamento de imagens indisponível ou não configurado")
    })
    @GetMapping("/imagem/visualizar")
    public ResponseEntity<UrlPreassinadaOutDto> gerarUrlPreAssinadaVisualizacao(
            @RequestParam("key") String key) {
        return ResponseEntity.ok(this.controller.gerarUrlPreAssinadaVisualizacao(key));
    }

    @Operation(summary = "Gerar URL pré-assinada para upload de imagem")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "URL pré-assinada e key gerados"),
            @ApiResponse(responseCode = "400", description = "Tipo de arquivo ausente ou não suportado (PNG, JPEG ou WEBP)"),
            @ApiResponse(responseCode = "502", description = "Armazenamento de imagens indisponível ou não configurado")
    })
    @PostMapping("/imagem/upload")
    public ResponseEntity<UploadImagemProdutoOutDto> gerarUrlPreAssinadaUpload(
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
            br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoInDto pedido) {
        return ResponseEntity.ok(this.controller.gerarUrlPreAssinadaUpload(pedido.contentType()));
    }

    @Operation(summary = "Criar produto", description = "Inserção de um novo produto na loja, acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Produto criado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos")
    })
    @PostMapping
    public ResponseEntity<ProdutoOutDto> create(@RequestBody ProdutoInDto produto) {
        ProdutoOutDto novoProduto = this.controller.create(produto);
        return ResponseEntity.status(HttpStatus.CREATED).body(novoProduto);
    }

    @Operation(summary = "Atualizar produto", description = "Atualização de um produto na loja, acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produto atualizado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos")
    })
    @PutMapping
    public ResponseEntity<ProdutoOutDto> update(@RequestBody ProdutoInDto produto) {
        ProdutoOutDto produtoAtualizado = this.controller.update(produto);
        return ResponseEntity.ok(produtoAtualizado);
    }

    @Operation(summary = "Listar produtos desativados", description = "Produtos tirados da loja, para o funcionário reativar")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de produtos desativados"),
            @ApiResponse(responseCode = "204", description = "Nenhum produto desativado"),
            @ApiResponse(responseCode = "403", description = "Sem a permissão PRODUTO_WRITE")
    })
    @GetMapping("/desativados")
    public ResponseEntity<Page<ProdutoOutDto>> listarDesativados(
            @RequestParam(name = "busca", required = false) String busca,
            @RequestParam(name = "autor", required = false) String autor,
            @RequestParam(name = "genero", required = false) List<String> genero,
            @RequestParam(name = "ordenarPor", required = false) OrdenacaoProdutoEnum ordenarPor,
            @RequestParam(name = "direcao", required = false) DirecaoOrdenacaoEnum direcao,
            @RequestParam(name = "pageSize", required = false, defaultValue = "10") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber) {
        FiltroProduto filtro = new FiltroProduto(busca, autor, genero, null, null, null, false, false, ordenarPor, direcao);
        return resposta(this.controller.listarDesativados(filtro, pageNumber, pageSize));
    }

    @Operation(summary = "Reativar produto", description = "Devolve à loja um produto desativado. Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Produto reativado (repetir a chamada não é erro)"),
            @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    })
    @PutMapping("/{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable("id") Long id) {
        this.controller.reativar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Desativar produto", description = "Tira o produto da loja sem apagá-lo: pedidos e devoluções antigos continuam com ele. Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Produto desativado (repetir a chamada não é erro)"),
            @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        this.controller.delete(id);
        return ResponseEntity.noContent().build();
    }
}
