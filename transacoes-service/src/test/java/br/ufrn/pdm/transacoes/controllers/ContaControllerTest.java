package br.ufrn.pdm.transacoes.controllers;

import br.ufrn.pdm.transacoes.dto.ContaResponse;
import br.ufrn.pdm.transacoes.dto.NovaContaRequest;
import br.ufrn.pdm.transacoes.models.TipoConta;
import br.ufrn.pdm.transacoes.services.ContaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ContaController.class)
class ContaControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ContaService service;

    @Test
    void criarResponde201ComLocation() throws Exception {   // CT01
        when(service.criar(eq(1L), any(NovaContaRequest.class)))
                .thenReturn(new ContaResponse(1L, "Nubank", TipoConta.CORRENTE, 150000, 150000));

        mvc.perform(post("/contas").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Nubank\",\"tipo\":\"CORRENTE\",\"saldoInicialCentavos\":150000}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/contas/1"))
                .andExpect(jsonPath("$.saldoAtualCentavos").value(150000));
    }

    @Test
    void camposObrigatoriosAusentesRespondem400() throws Exception {
        mvc.perform(post("/contas").header("X-Usuario-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.length()").value(3));
        verifyNoInteractions(service);
    }

    @Test
    void listarDevolveContasDoService() throws Exception {
        when(service.listar(1L)).thenReturn(List.of(new ContaResponse(1L, "Nubank", TipoConta.CORRENTE, 1000, 1300)));

        mvc.perform(get("/contas").header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].saldoAtualCentavos").value(1300));
    }

    @Test
    void semHeaderDeUsuarioResponde400() throws Exception {   // CT05
        mvc.perform(get("/contas")).andExpect(status().isBadRequest());
    }
}
