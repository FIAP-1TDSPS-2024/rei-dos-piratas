package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Quantidade desejada de um produto que já está no carrinho; zero tira o item. */
public record QuantidadeCarrinhoInDto(

        @NotNull(message = "O produto não pode ser nulo")
        Long produtoId,

        @Min(value = 0, message = "A quantidade não pode ser negativa")
        int quantidade
){}
