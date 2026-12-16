package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.CupomController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CondicaoDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(CupomRestController.class)
class CupomRestControllerTest {

    @Autowired MockMvc mvc;
    @MockBean CupomController controller;

    private static final String CORPO = """
            {"codigo":"natal", "descricao":"Natal", "alvo":"ITENS", "tipo_desconto":"PERCENTUAL", "valor":15,
             "valor_maximo_desconto":40.00, "valido_de":"2026-12-20T03:00:00Z", "valido_ate":"2027-01-20T03:00:00Z",
             "limite_usos":100, "limite_usos_por_cliente":1,
             "grupos":[{"condicoes":[{"campo":"PEDIDO_SUBTOTAL", "operador":"MAIOR_OU_IGUAL", "valor":"100"}]}]}
            """;

    private static CupomOutDto cupom() {
        return new CupomOutDto(1L, "NATAL", "Natal", "ITENS", "PERCENTUAL", new BigDecimal("15"),
                new BigDecimal("40.00"), Instant.parse("2026-12-20T03:00:00Z"), Instant.parse("2027-01-20T03:00:00Z"),
                100, 0, 1, true, false, Instant.parse("2026-12-16T15:00:00Z"),
                List.of(new CupomOutDto.GrupoCondicoesOutDto(1,
                        List.of(new CondicaoDto("PEDIDO_SUBTOTAL", "MAIOR_OU_IGUAL", "100")))));
    }

    @Test
    void listaPaginadaEmSnakeCase() throws Exception {
        when(controller.listar(0, 20)).thenReturn(new Page<>(1, 0, List.of(cupom())));

        mvc.perform(get("/cupons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page_items[0].codigo", is("NATAL")))
                .andExpect(jsonPath("$.page_items[0].tipo_desconto", is("PERCENTUAL")))
                .andExpect(jsonPath("$.page_items[0].limite_usos_por_cliente", is(1)))
                .andExpect(jsonPath("$.page_items[0].grupos[0].condicoes[0].operador", is("MAIOR_OU_IGUAL")));
    }

    @Test
    void listaVaziaResponde204() throws Exception {
        when(controller.listar(2, 5)).thenReturn(new Page<>(0, 2, List.of()));

        mvc.perform(get("/cupons").param("pageNumber", "2").param("pageSize", "5")).andExpect(status().isNoContent());
    }

    @Test
    void buscaPorId() throws Exception {
        when(controller.buscar(1L)).thenReturn(cupom());

        mvc.perform(get("/cupons/1")).andExpect(status().isOk()).andExpect(jsonPath("$.usado", is(false)));
    }

    @Test
    void buscaInexistenteSegueOTratamentoGlobal() throws Exception {
        // O GlobalExceptionHandler responde 400 para ResourceNotFoundException (comportamento atual do projeto)
        when(controller.buscar(9L)).thenThrow(new ResourceNotFoundException("Cupom 9 não encontrado."));

        mvc.perform(get("/cupons/9")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Cupom 9 não encontrado.")));
    }

    @Test
    void criacaoResponde201ELeOCorpoEmSnakeCase() throws Exception {
        when(controller.criar(any())).thenReturn(cupom());

        mvc.perform(post("/cupons").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(1)));
        verify(controller).criar(argThat(dto -> dto.tipoDesconto().equals("PERCENTUAL")
                && dto.limiteUsosPorCliente() == 1
                && dto.validoDe().equals(Instant.parse("2026-12-20T03:00:00Z"))
                && dto.grupos().get(0).condicoes().get(0).campo().equals("PEDIDO_SUBTOTAL")));
    }

    @Test
    void criacaoInvalidaResponde400ComOsErros() throws Exception {
        when(controller.criar(any())).thenThrow(new ValidacaoException(
                Map.of("percentualAte100", "O desconto percentual deve ser de até 100%")));

        mvc.perform(post("/cupons").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest());
    }

    @Test
    void codigoRepetidoResponde400() throws Exception {
        when(controller.criar(any())).thenThrow(new UniqueKeyDuplicatedException("Já existe um cupom com esse código."));

        mvc.perform(post("/cupons").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest());
    }

    @Test
    void edicaoDeCupomUsadoRecusadaResponde400ComAMensagem() throws Exception {
        when(controller.atualizar(eq(1L), any())).thenThrow(new RegraDeNegocioException("O cupom já foi usado."));

        mvc.perform(put("/cupons/1").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("O cupom já foi usado.")));
    }

    @Test
    void edicaoResponde200() throws Exception {
        when(controller.atualizar(eq(1L), any())).thenReturn(cupom());

        mvc.perform(put("/cupons/1").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isOk());
    }

    @Test
    void desativarEReativar() throws Exception {
        when(controller.desativar(1L)).thenReturn(cupom());
        when(controller.reativar(1L)).thenReturn(cupom());

        mvc.perform(put("/cupons/1/desativar")).andExpect(status().isOk());
        mvc.perform(put("/cupons/1/reativar")).andExpect(status().isOk());
        verify(controller).desativar(1L);
        verify(controller).reativar(1L);
    }

    @Test
    void catalogo() throws Exception {
        when(controller.catalogo()).thenReturn(new CatalogoRegrasCupomOutDto(
                List.of(new CatalogoRegrasCupomOutDto.CampoOutDto("PRODUTO_CONDICAO", "Condição", "PRODUTO", "ENUM",
                        List.of("NOVO", "USADO"))),
                List.of(new CatalogoRegrasCupomOutDto.OperadorOutDto("ENTRE", "está no intervalo",
                        List.of("NUMERO", "DATA"), "DOIS"))));

        mvc.perform(get("/cupons/catalogo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campos[0].tipo_dado", is("ENUM")))
                .andExpect(jsonPath("$.campos[0].opcoes[1]", is("USADO")))
                .andExpect(jsonPath("$.operadores[0].aridade", is("DOIS")));
    }
}
