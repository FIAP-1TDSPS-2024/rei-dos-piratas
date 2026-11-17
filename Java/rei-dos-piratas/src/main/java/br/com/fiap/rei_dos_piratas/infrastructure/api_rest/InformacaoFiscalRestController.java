package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CatalogoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/informacoes-fiscais")
@Tag(name = "Informações fiscais", description = "Perfis fiscais reutilizados pelos produtos (NCM, CFOP, CSOSN...)")
public class InformacaoFiscalRestController {

    private final InformacaoFiscalController controller;

    public InformacaoFiscalRestController(InformacaoFiscalController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Listar perfis fiscais")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de perfis"),
            @ApiResponse(responseCode = "204", description = "Nenhum perfil")
    })
    @GetMapping
    public ResponseEntity<Page<InformacaoFiscalOutDto>> listAll(
            @RequestParam(name = "pageSize", required = false, defaultValue = "10") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber) {
        Page<InformacaoFiscalOutDto> pagina = controller.listAll(pageNumber, pageSize);
        return pagina.pageItems().isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(pagina);
    }

    @Operation(summary = "Códigos fiscais cadastrados", description = "NCMs, origens, CFOPs, CSOSNs, CSTs de PIS/COFINS, CESTs e unidades para montar um perfil")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Catálogo de códigos"))
    @GetMapping("/catalogo")
    public ResponseEntity<CatalogoFiscalOutDto> catalogo() {
        return ResponseEntity.ok(controller.catalogo());
    }

    @Operation(summary = "Buscar perfil fiscal")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil encontrado"),
            @ApiResponse(responseCode = "404", description = "Perfil não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<InformacaoFiscalOutDto> findById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(controller.findById(id));
    }

    @Operation(summary = "Criar perfil fiscal")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Perfil criado"),
            @ApiResponse(responseCode = "400", description = "Código inexistente, regra fiscal violada ou nome repetido")
    })
    @PostMapping
    public ResponseEntity<InformacaoFiscalOutDto> create(@RequestBody InformacaoFiscalInDto informacaoFiscal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(controller.create(informacaoFiscal));
    }

    @Operation(summary = "Atualizar perfil fiscal", description = "Vale para todos os produtos que usam o perfil")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil atualizado"),
            @ApiResponse(responseCode = "400", description = "Código inexistente, regra fiscal violada ou nome repetido"),
            @ApiResponse(responseCode = "404", description = "Perfil não encontrado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<InformacaoFiscalOutDto> update(@PathVariable("id") Long id,
                                                         @RequestBody InformacaoFiscalInDto informacaoFiscal) {
        return ResponseEntity.ok(controller.update(id, informacaoFiscal));
    }

    @Operation(summary = "Excluir perfil fiscal", description = "Só perfil sem produtos")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Perfil excluído"),
            @ApiResponse(responseCode = "400", description = "Perfil em uso por produtos"),
            @ApiResponse(responseCode = "404", description = "Perfil não encontrado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        controller.delete(id);
        return ResponseEntity.noContent().build();
    }
}
