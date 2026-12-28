package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Produtos", description = "Operações para consulta e inserção de produtos")
@RestController
@RequestMapping("/produtos/series")
public class SerieRestController {

    private final SerieController controller;

    public SerieRestController(SerieController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Listar as séries", description = "Em ordem alfabética, inclusive as que ainda não têm produto")
    @ApiResponse(responseCode = "200", description = "Séries cadastradas")
    @GetMapping
    public ResponseEntity<List<SerieOutDto>> listar() {
        return ResponseEntity.ok(controller.listar());
    }

    @Operation(summary = "Cadastrar série", description = "O nome é único, sem diferenciar acento e maiúscula. Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Série cadastrada"),
            @ApiResponse(responseCode = "400", description = "Nome inválido ou repetido")
    })
    @PostMapping
    public ResponseEntity<SerieOutDto> cadastrar(@RequestBody SerieInDto serie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(controller.cadastrar(serie.nome()));
    }

    @Operation(summary = "Renomear série", description = "Vale para todos os volumes. Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Série renomeada"),
            @ApiResponse(responseCode = "400", description = "Nome inválido ou repetido"),
            @ApiResponse(responseCode = "404", description = "Série não encontrada")
    })
    @PutMapping("/{id}")
    public ResponseEntity<SerieOutDto> renomear(@PathVariable("id") Long id, @RequestBody SerieInDto serie) {
        return ResponseEntity.ok(controller.renomear(id, serie.nome()));
    }
}
