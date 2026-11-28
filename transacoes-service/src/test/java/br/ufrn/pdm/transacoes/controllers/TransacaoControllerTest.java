package br.ufrn.pdm.transacoes.controllers;

import br.ufrn.pdm.transacoes.dto.NovaTransacaoRequest;
import br.ufrn.pdm.transacoes.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.transacoes.exceptions.RegraNegocioException;
import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Natureza;
import br.ufrn.pdm.transacoes.models.Transacao;
import br.ufrn.pdm.transacoes.services.TransacaoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransacaoController.class)
class TransacaoControllerTest {

    private static final String VALIDA = """
            {"contaId":1,"descricao":"Supermercado","valorCentavos":29000,
             "natureza":"DESPESA","categoria":"ALIMENTACAO","data":"2026-11-28"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TransacaoService service;

    @Test
    void criarResponde201ComLocationECorpo() throws Exception {
        when(service.criar(eq(1L), any(NovaTransacaoRequest.class))).thenReturn(transacao(42L));

        mvc.perform(post("/transacoes").header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALIDA))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/transacoes/42"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.contaId").value(1))
                .andExpect(jsonPath("$.natureza").value("DESPESA"))
                .andExpect(jsonPath("$.data").value("2026-11-28"))
                .andExpect(jsonPath("$.criadaEm").value("2026-11-28T14:03:12Z"));
    }

    @Test
    void valorZeroResponde400ComErroNoCampo() throws Exception {   // CT02
        mvc.perform(post("/transacoes").header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALIDA.replace("29000", "0")))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.instance").value("/transacoes"))
                .andExpect(jsonPath("$.erros[0].campo").value("valorCentavos"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("deve ser maior que zero"));
        verifyNoInteractions(service);
    }

    @Test
    void dataFuturaResponde400() throws Exception {   // CT03
        String amanha = LocalDate.now().plusDays(1).toString();
        mvc.perform(post("/transacoes").header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALIDA.replace("2026-11-28", amanha)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo").value(hasItem("data")));
    }

    @Test
    void regraDeCampoDoServiceResponde400NoMesmoFormatoDoValid() throws Exception {
        when(service.criar(eq(1L), any())).thenThrow(new RegraNegocioException("data", "não pode ser futura"));

        mvc.perform(post("/transacoes").header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Um ou mais campos são inválidos."))
                .andExpect(jsonPath("$.erros.length()").value(1))
                .andExpect(jsonPath("$.erros[0].campo").value("data"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("não pode ser futura"));
    }

    @Test
    void regraSemCampoDoServiceResponde400SoComDetail() throws Exception {
        when(service.criar(eq(1L), any())).thenThrow(new RegraNegocioException("Regra qualquer."));

        mvc.perform(post("/transacoes").header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Regra qualquer."))
                .andExpect(jsonPath("$.erros").doesNotExist());
    }

    @Test
    void contaDeOutroUsuarioResponde404() throws Exception {   // CT04
        when(service.criar(eq(2L), any())).thenThrow(new RecursoNaoEncontradoException("Conta não encontrada."));

        mvc.perform(post("/transacoes").header("X-Usuario-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON).content(VALIDA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Conta não encontrada."));
    }

    @Test
    void semHeaderDeUsuarioResponde400() throws Exception {   // CT05
        mvc.perform(post("/transacoes").contentType(MediaType.APPLICATION_JSON).content(VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O header X-Usuario-Id é obrigatório."));
        mvc.perform(get("/transacoes"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void headerDeUsuarioNaoNumericoResponde400() throws Exception {
        mvc.perform(get("/transacoes").header("X-Usuario-Id", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void naturezaForaDoEnumResponde400() throws Exception {
        mvc.perform(post("/transacoes").header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALIDA.replace("DESPESA", "GASTO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"));
    }

    @Test
    void listarConverteMesEFiltros() throws Exception {
        when(service.listar(1L, YearMonth.of(2026, 11), 1L, Categoria.ALIMENTACAO))
                .thenReturn(List.of(transacao(42L)));

        mvc.perform(get("/transacoes").header("X-Usuario-Id", "1")
                        .param("mes", "2026-11").param("contaId", "1").param("categoria", "ALIMENTACAO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void listarSemMesPassaNuloParaOService() throws Exception {
        mvc.perform(get("/transacoes").header("X-Usuario-Id", "1"))
                .andExpect(status().isOk());
        verify(service).listar(1L, null, null, null);
    }

    @Test
    void mesInvalidoResponde400() throws Exception {
        mvc.perform(get("/transacoes").header("X-Usuario-Id", "1").param("mes", "2026-13"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void buscarInexistenteResponde404() throws Exception {
        when(service.buscar(1L, 99L)).thenThrow(new RecursoNaoEncontradoException("Transação não encontrada."));

        mvc.perform(get("/transacoes/99").header("X-Usuario-Id", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void removerResponde204() throws Exception {
        mvc.perform(delete("/transacoes/42").header("X-Usuario-Id", "1"))
                .andExpect(status().isNoContent());
        verify(service).remover(1L, 42L);
    }

    @Test
    void removerInexistenteResponde404() throws Exception {
        doThrow(new RecursoNaoEncontradoException("Transação não encontrada.")).when(service).remover(1L, 99L);

        mvc.perform(delete("/transacoes/99").header("X-Usuario-Id", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void erroInesperadoResponde500SemDetalhesInternos() throws Exception {
        when(service.buscar(1L, 1L)).thenThrow(new IllegalStateException("senha do banco: 123"));

        mvc.perform(get("/transacoes/1").header("X-Usuario-Id", "1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado."));
    }

    @Test
    void corsLiberaOAppFlutterWebEmLocalhost() throws Exception {
        mvc.perform(get("/transacoes").header("X-Usuario-Id", "1").header("Origin", "http://localhost:54321"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:54321"));
    }

    private static Transacao transacao(Long id) {
        Transacao t = new Transacao(1L, 1L, "Supermercado", 29000, Natureza.DESPESA, Categoria.ALIMENTACAO,
                LocalDate.of(2026, 11, 28), Instant.parse("2026-11-28T14:03:12Z"));
        ReflectionTestUtils.setField(t, "id", id);
        return t;
    }
}
