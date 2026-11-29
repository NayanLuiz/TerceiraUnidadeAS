package br.ufrn.pdm.alertas.services;

import br.ufrn.pdm.alertas.dto.AlterarOrcamentoRequest;
import br.ufrn.pdm.alertas.dto.NovoOrcamentoRequest;
import br.ufrn.pdm.alertas.dto.OrcamentoResponse;
import br.ufrn.pdm.alertas.exceptions.ConflitoException;
import br.ufrn.pdm.alertas.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.alertas.exceptions.RegraNegocioException;
import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.GastoMensal;
import br.ufrn.pdm.alertas.models.GastoMensalId;
import br.ufrn.pdm.alertas.models.Orcamento;
import br.ufrn.pdm.alertas.repositories.GastoMensalRepository;
import br.ufrn.pdm.alertas.repositories.OrcamentoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrcamentoServiceTest {

    private static final Long USUARIO = 1L;
    /** 01/12/2026 01h UTC ainda é 30/11 em São Paulo: o mês atual é novembro. */
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);

    private OrcamentoRepository orcamentoRepository;
    private GastoMensalRepository gastoRepository;
    private OrcamentoService service;

    @BeforeEach
    void setUp() {
        orcamentoRepository = mock(OrcamentoRepository.class);
        gastoRepository = mock(GastoMensalRepository.class);
        when(gastoRepository.findById(any())).thenReturn(Optional.empty());
        when(orcamentoRepository.saveAndFlush(any())).thenAnswer(inv -> comId(inv.getArgument(0), 3L));
        service = new OrcamentoService(orcamentoRepository, gastoRepository, RELOGIO);
    }

    @Test
    void criarJaMostraGastoAnterior() {   // CT09, RN10
        when(gastoRepository.findById(new GastoMensalId(USUARIO, Categoria.LAZER, NOVEMBRO)))
                .thenReturn(Optional.of(gasto(Categoria.LAZER, 15000)));

        OrcamentoResponse r = service.criar(USUARIO, new NovoOrcamentoRequest(Categoria.LAZER, 100000L));

        assertThat(r.id()).isEqualTo(3L);
        assertThat(r.gastoCentavos()).isEqualTo(15000);
        assertThat(r.percentual()).isEqualTo(15);
    }

    @Test
    void salarioNaoTemOrcamento() {   // RN08
        assertThatThrownBy(() -> service.criar(USUARIO, new NovoOrcamentoRequest(Categoria.SALARIO, 1000L)))
                .isInstanceOf(RegraNegocioException.class)
                .extracting("campo").isEqualTo("categoria");
        verify(orcamentoRepository, never()).saveAndFlush(any());
    }

    @Test
    void segundoOrcamentoNaMesmaCategoriaEhConflito() {   // CT22, RN07
        when(orcamentoRepository.existsByUsuarioIdAndCategoria(USUARIO, Categoria.ALIMENTACAO)).thenReturn(true);

        assertThatThrownBy(() -> service.criar(USUARIO, new NovoOrcamentoRequest(Categoria.ALIMENTACAO, 1000L)))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void conflitoDetectadoPeloBancoTambemEh409() {   // dois POST simultâneos
        doThrow(new DataIntegrityViolationException("uk")).when(orcamentoRepository).saveAndFlush(any());

        assertThatThrownBy(() -> service.criar(USUARIO, new NovoOrcamentoRequest(Categoria.ALIMENTACAO, 1000L)))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void listarUsaGastoDoMesEPercentualArredondadoParaBaixo() {   // CT07, RF10
        when(orcamentoRepository.findByUsuarioIdOrderByCategoriaAsc(USUARIO)).thenReturn(List.of(
                orcamento(1L, Categoria.ALIMENTACAO, 100000), orcamento(2L, Categoria.LAZER, 30000)));
        when(gastoRepository.findByIdUsuarioIdAndIdAnoMes(USUARIO, "2026-11"))
                .thenReturn(List.of(gasto(Categoria.ALIMENTACAO, 107999)));

        List<OrcamentoResponse> lista = service.listar(USUARIO, null);

        assertThat(lista).extracting(OrcamentoResponse::gastoCentavos).containsExactly(107999L, 0L);
        assertThat(lista).extracting(OrcamentoResponse::percentual).containsExactly(107L, 0L);
    }

    @Test
    void listarDeOutroMes() {
        when(orcamentoRepository.findByUsuarioIdOrderByCategoriaAsc(USUARIO)).thenReturn(List.of());

        service.listar(USUARIO, YearMonth.of(2026, 10));

        verify(gastoRepository).findByIdUsuarioIdAndIdAnoMes(USUARIO, "2026-10");
    }

    @Test
    void alterarLimite() {   // RF11
        Orcamento o = orcamento(3L, Categoria.ALIMENTACAO, 100000);
        when(orcamentoRepository.findByIdAndUsuarioId(3L, USUARIO)).thenReturn(Optional.of(o));

        OrcamentoResponse r = service.alterarLimite(USUARIO, 3L, new AlterarOrcamentoRequest(120000L));

        assertThat(r.limiteCentavos()).isEqualTo(120000);
        assertThat(o.getLimiteCentavos()).isEqualTo(120000);
    }

    @Test
    void orcamentoDeOutroUsuarioEh404() {
        when(orcamentoRepository.findByIdAndUsuarioId(3L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(2L, 3L)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.alterarLimite(2L, 3L, new AlterarOrcamentoRequest(1L)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private static Orcamento orcamento(Long id, Categoria categoria, long limite) {
        return comId(new Orcamento(USUARIO, categoria, limite, Instant.EPOCH), id);
    }

    private static Orcamento comId(Orcamento o, Long id) {
        ReflectionTestUtils.setField(o, "id", id);
        return o;
    }

    private static GastoMensal gasto(Categoria categoria, long total) {
        GastoMensal g = new GastoMensal(new GastoMensalId(USUARIO, categoria, NOVEMBRO), Instant.EPOCH);
        g.atualizarTotal(total, Instant.EPOCH);
        return g;
    }
}
