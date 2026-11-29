package br.ufrn.pdm.alertas.controllers;

import br.ufrn.pdm.alertas.dto.AlterarOrcamentoRequest;
import br.ufrn.pdm.alertas.dto.NovoOrcamentoRequest;
import br.ufrn.pdm.alertas.dto.OrcamentoResponse;
import br.ufrn.pdm.alertas.exceptions.ConflitoException;
import br.ufrn.pdm.alertas.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.alertas.exceptions.RegraNegocioException;
import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.services.OrcamentoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrcamentoController.class)
class OrcamentoControllerTest {

    private static final String CORPO = "{\"categoria\":\"ALIMENTACAO\",\"limiteCentavos\":100000}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private OrcamentoService service;

    @Test
    void criarResponde201ComLocation() throws Exception {
        when(service.criar(eq(1L), any(NovoOrcamentoRequest.class)))
                .thenReturn(new OrcamentoResponse(3L, Categoria.ALIMENTACAO, 100000, 0, 0));

        mvc.perform(post("/orcamentos").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/orcamentos/3"))
                .andExpect(jsonPath("$.percentual").value(0));
    }

    @Test
    void limiteZeroResponde400ComErroNoCampo() throws Exception {
        mvc.perform(post("/orcamentos").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoria\":\"ALIMENTACAO\",\"limiteCentavos\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("limiteCentavos"));
        verifyNoInteractions(service);
    }

    @Test
    void salarioResponde400ComErroNoCampo() throws Exception {   // RN08
        when(service.criar(eq(1L), any())).thenThrow(new RegraNegocioException("categoria", "não aceita orçamento para SALARIO"));

        mvc.perform(post("/orcamentos").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoria\":\"SALARIO\",\"limiteCentavos\":1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("categoria"));
    }

    @Test
    void duplicadoResponde409() throws Exception {   // CT22
        when(service.criar(eq(1L), any())).thenThrow(new ConflitoException("Já existe orçamento para a categoria ALIMENTACAO."));

        mvc.perform(post("/orcamentos").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.instance").value("/orcamentos"));
    }

    @Test
    void listarRepassaOMes() throws Exception {   // CT07
        when(service.listar(1L, YearMonth.of(2026, 11)))
                .thenReturn(List.of(new OrcamentoResponse(3L, Categoria.ALIMENTACAO, 100000, 25000, 25)));

        mvc.perform(get("/orcamentos").param("mes", "2026-11").header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gastoCentavos").value(25000))
                .andExpect(jsonPath("$[0].percentual").value(25));
    }

    @Test
    void mesInvalidoResponde400() throws Exception {
        mvc.perform(get("/orcamentos").param("mes", "2026-13").header("X-Usuario-Id", "1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void alterarResponde200() throws Exception {
        when(service.alterarLimite(eq(1L), eq(3L), any(AlterarOrcamentoRequest.class)))
                .thenReturn(new OrcamentoResponse(3L, Categoria.ALIMENTACAO, 120000, 0, 0));

        mvc.perform(put("/orcamentos/3").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limiteCentavos\":120000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limiteCentavos").value(120000));
    }

    @Test
    void removerResponde204() throws Exception {
        mvc.perform(delete("/orcamentos/3").header("X-Usuario-Id", "1")).andExpect(status().isNoContent());
        verify(service).remover(1L, 3L);
    }

    @Test
    void removerInexistenteResponde404() throws Exception {
        doThrow(new RecursoNaoEncontradoException("Orçamento não encontrado.")).when(service).remover(1L, 9L);

        mvc.perform(delete("/orcamentos/9").header("X-Usuario-Id", "1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Orçamento não encontrado."));
    }

    @Test
    void semHeaderDeUsuarioResponde400() throws Exception {   // CT05
        mvc.perform(get("/orcamentos")).andExpect(status().isBadRequest());
        mvc.perform(post("/orcamentos").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
