package br.ufrn.pdm.alertas.controllers;

import br.ufrn.pdm.alertas.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.TipoAlerta;
import br.ufrn.pdm.alertas.services.AlertaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AlertaController.class)
class AlertaControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AlertaService service;

    @Test
    void listarTodosPorPadrao() throws Exception {
        Alerta alerta = new Alerta(1L, TipoAlerta.PROXIMO_DO_TETO, Categoria.ALIMENTACAO, YearMonth.of(2026, 11),
                "Alimentação passou de 80% do orçamento: R$ 820,00 de R$ 1.000,00.", 42L,
                Instant.parse("2026-11-28T14:03:13Z"));
        when(service.listar(1L, false)).thenReturn(List.of(alerta));

        mvc.perform(get("/alertas").header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("PROXIMO_DO_TETO"))
                .andExpect(jsonPath("$[0].anoMes").value("2026-11"))
                .andExpect(jsonPath("$[0].transacaoId").value(42))
                .andExpect(jsonPath("$[0].lido").value(false))
                .andExpect(jsonPath("$[0].criadoEm").value("2026-11-28T14:03:13Z"));
    }

    @Test
    void filtroDeNaoLidos() throws Exception {
        when(service.listar(1L, true)).thenReturn(List.of());

        mvc.perform(get("/alertas").param("naoLidos", "true").header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        verify(service).listar(1L, true);
    }

    @Test
    void marcarComoLidoResponde204() throws Exception {   // CT21
        mvc.perform(patch("/alertas/10/lido").header("X-Usuario-Id", "1")).andExpect(status().isNoContent());
        verify(service).marcarComoLido(1L, 10L);
    }

    @Test
    void marcarInexistenteResponde404() throws Exception {
        doThrow(new RecursoNaoEncontradoException("Alerta não encontrado.")).when(service).marcarComoLido(1L, 99L);

        mvc.perform(patch("/alertas/99/lido").header("X-Usuario-Id", "1")).andExpect(status().isNotFound());
    }

    @Test
    void semHeaderDeUsuarioResponde400() throws Exception {   // CT05
        mvc.perform(get("/alertas")).andExpect(status().isBadRequest());
        mvc.perform(patch("/alertas/10/lido")).andExpect(status().isBadRequest());
    }
}
