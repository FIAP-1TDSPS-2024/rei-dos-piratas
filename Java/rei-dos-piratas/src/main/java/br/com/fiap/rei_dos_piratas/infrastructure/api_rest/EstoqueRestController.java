package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.interfaces.controller.EstoqueController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Não criar GET aqui: a leitura de /produtos/** é pública. */
@Tag(name = "Produtos", description = "Operações para consulta e inserção de produtos")
@RestController
@RequestMapping("/produtos/estoque")
public class EstoqueRestController {
    private final EstoqueController controller;

    public EstoqueRestController(EstoqueController controller) {
        this.controller = controller;
    }

    @Operation(summary = "Mudar o estoque de um produto", description = "Informe a diferença (ajuste) ou o valor novo com o "
            + "que estava na tela (estoque e estoque_esperado). Acessível para funcionários")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estoque gravado"),
            @ApiResponse(responseCode = "400", description = "Pedido incompleto, valor inválido ou estoque ficaria negativo"),
            @ApiResponse(responseCode = "409", description = "O estoque já é outro: nada foi gravado, e a resposta traz o atual")
    })
    @PutMapping
    public ResponseEntity<AjusteEstoqueOutDto> atualizar(@RequestBody EstoqueInDto mudanca) {
        return ResponseEntity.ok(controller.atualizar(mudanca));
    }
}
