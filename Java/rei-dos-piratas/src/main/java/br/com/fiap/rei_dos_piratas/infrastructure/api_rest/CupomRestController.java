package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.controller.CupomController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cupons")
@Tag(name = "Cupons", description = "Cupons de desconto (painel do funcionário)")
public class CupomRestController {

    private final CupomController controller;

    public CupomRestController(CupomController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Listar cupons", description = "Do mais recente para o mais antigo")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de cupons"),
            @ApiResponse(responseCode = "204", description = "Nenhum cupom")
    })
    @GetMapping
    public ResponseEntity<Page<CupomOutDto>> listar(
            @RequestParam(name = "pageSize", required = false, defaultValue = "20") Integer pageSize,
            @RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber) {
        Page<CupomOutDto> pagina = controller.listar(pageNumber, pageSize);
        return pagina.pageItems().isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(pagina);
    }

    @Operation(summary = "Campos e operadores das condições",
            description = "Catálogo para montar as condições: tipo de cada campo, valores aceitos e operadores válidos por tipo")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Catálogo"))
    @GetMapping("/catalogo")
    public ResponseEntity<CatalogoRegrasCupomOutDto> catalogo() {
        return ResponseEntity.ok(controller.catalogo());
    }

    @Operation(summary = "Buscar cupom")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cupom encontrado"),
            @ApiResponse(responseCode = "404", description = "Cupom não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<CupomOutDto> buscar(@PathVariable("id") Long id) {
        return ResponseEntity.ok(controller.buscar(id));
    }

    @Operation(summary = "Criar cupom",
            description = "Grupos de condições: E dentro do grupo, OU entre grupos; sem grupos o cupom vale para tudo")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cupom criado, ativo e sem usos"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, condição inválida ou código repetido")
    })
    @PostMapping
    public ResponseEntity<CupomOutDto> criar(@RequestBody CupomInDto cupom) {
        return ResponseEntity.status(HttpStatus.CREATED).body(controller.criar(cupom));
    }

    @Operation(summary = "Atualizar cupom",
            description = "Cupom já usado só aceita mudar descrição, fim da validade, limites de uso e situação")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cupom atualizado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, código repetido ou cupom usado"),
            @ApiResponse(responseCode = "404", description = "Cupom não encontrado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<CupomOutDto> atualizar(@PathVariable("id") Long id, @RequestBody CupomInDto cupom) {
        return ResponseEntity.ok(controller.atualizar(id, cupom));
    }

    @Operation(summary = "Desativar cupom", description = "Deixa de valer em pedidos novos; o histórico fica")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cupom desativado"),
            @ApiResponse(responseCode = "404", description = "Cupom não encontrado")
    })
    @PutMapping("/{id}/desativar")
    public ResponseEntity<CupomOutDto> desativar(@PathVariable("id") Long id) {
        return ResponseEntity.ok(controller.desativar(id));
    }

    @Operation(summary = "Reativar cupom")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cupom reativado"),
            @ApiResponse(responseCode = "404", description = "Cupom não encontrado")
    })
    @PutMapping("/{id}/reativar")
    public ResponseEntity<CupomOutDto> reativar(@PathVariable("id") Long id) {
        return ResponseEntity.ok(controller.reativar(id));
    }
}
