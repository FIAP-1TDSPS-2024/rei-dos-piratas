package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import br.com.fiap.rei_dos_piratas.interfaces.controller.GeneroController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Produtos", description = "Operações para consulta e inserção de produtos")
@RestController
@RequestMapping("/produtos/generos")
public class GeneroRestController {

    private final GeneroController controller;

    public GeneroRestController(GeneroController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Cadastrar gênero", description = "O código é gerado a partir do nome e não muda mais. Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Gênero cadastrado"),
            @ApiResponse(responseCode = "400", description = "Nome inválido ou repetido")
    })
    @PostMapping
    public ResponseEntity<GeneroOutDto> cadastrar(@RequestBody GeneroInDto genero) {
        return ResponseEntity.status(HttpStatus.CREATED).body(controller.cadastrar(genero.nome()));
    }

    @Operation(summary = "Renomear gênero", description = "Muda só o nome exibido. Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Gênero renomeado"),
            @ApiResponse(responseCode = "400", description = "Nome inválido ou repetido"),
            @ApiResponse(responseCode = "404", description = "Gênero não encontrado")
    })
    @PutMapping("/{codigo}")
    public ResponseEntity<GeneroOutDto> renomear(@PathVariable("codigo") String codigo, @RequestBody GeneroInDto genero) {
        return ResponseEntity.ok(controller.renomear(codigo, genero.nome()));
    }
}
