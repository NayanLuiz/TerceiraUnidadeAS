package br.ufrn.pdm.alertas.services;

import br.ufrn.pdm.alertas.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.alertas.messaging.TipoEvento;
import br.ufrn.pdm.alertas.messaging.TransacaoEvent;
import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.GastoMensal;
import br.ufrn.pdm.alertas.models.GastoMensalId;
import br.ufrn.pdm.alertas.models.Natureza;
import br.ufrn.pdm.alertas.models.Orcamento;
import br.ufrn.pdm.alertas.models.TipoAlerta;
import br.ufrn.pdm.alertas.repositories.AlertaRepository;
import br.ufrn.pdm.alertas.repositories.EventoProcessadoRepository;
import br.ufrn.pdm.alertas.repositories.GastoMensalRepository;
import br.ufrn.pdm.alertas.repositories.OrcamentoRepository;
import br.ufrn.pdm.alertas.rules.GastoAltoRule;
import br.ufrn.pdm.alertas.rules.ProximoDoTetoRule;
import br.ufrn.pdm.alertas.rules.RegraAlerta;
import br.ufrn.pdm.alertas.rules.TetoEstouradoRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Repositories mockados, com gasto_mensal e evento_processado guardados em memória
 * para o teste enxergar o estado entre eventos. As regras são as reais.
 */
class AlertaServiceTest {

    private static final Long USUARIO = 1L;
    private static final long LIMITE = 100_000;
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-11-28T14:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 28);

    private final Map<GastoMensalId, GastoMensal> gastos = new HashMap<>();
    private final Set<UUID> processados = new HashSet<>();

    private OrcamentoRepository orcamentoRepository;
    private AlertaRepository alertaRepository;
    private AlertaService service;

    @BeforeEach
    void setUp() {
        EventoProcessadoRepository eventoRepository = mock(EventoProcessadoRepository.class);
        when(eventoRepository.registrar(any(), anyString()))
                .thenAnswer(inv -> processados.add(inv.getArgument(0)) ? 1 : 0);

        GastoMensalRepository gastoRepository = mock(GastoMensalRepository.class);
        when(gastoRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(gastos.get(inv.getArgument(0))));
        when(gastoRepository.save(any())).thenAnswer(inv -> {
            GastoMensal g = inv.getArgument(0);
            gastos.put(g.getId(), g);
            return g;
        });

        orcamentoRepository = mock(OrcamentoRepository.class);
        when(orcamentoRepository.findByUsuarioIdAndCategoria(any(), any())).thenReturn(Optional.empty());
        alertaRepository = mock(AlertaRepository.class);
        when(alertaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<RegraAlerta> regras = List.of(new ProximoDoTetoRule(), new TetoEstouradoRule(), new GastoAltoRule());
        service = new AlertaService(regras, eventoRepository, gastoRepository, orcamentoRepository,
                alertaRepository, RELOGIO);
    }

    @Test
    void despesaSomaNoGastoDoMes() {   // CT07
        comOrcamento(Categoria.ALIMENTACAO);

        List<Alerta> alertas = service.processar(criada(25000));

        assertThat(gasto(Categoria.ALIMENTACAO, YearMonth.of(2026, 11))).isEqualTo(25000);
        assertThat(alertas).isEmpty();
    }

    @Test
    void receitaNaoMexeNoGasto() {   // CT08
        comOrcamento(Categoria.ALIMENTACAO);

        service.processar(evento(TipoEvento.TRANSACAO_CRIADA, Natureza.RECEITA, Categoria.ALIMENTACAO, 50000, HOJE));

        assertThat(gastos).isEmpty();
        verify(alertaRepository, never()).save(any());
    }

    @Test
    void despesaSemOrcamentoAtualizaGastoSemAlerta() {   // CT09, RN10
        List<Alerta> alertas = service.processar(
                evento(TipoEvento.TRANSACAO_CRIADA, Natureza.DESPESA, Categoria.LAZER, 90000, HOJE));

        assertThat(gasto(Categoria.LAZER, YearMonth.of(2026, 11))).isEqualTo(90000);
        assertThat(alertas).isEmpty();
    }

    @Test
    void sequenciaDaDemoGeraCadaAlertaUmaVez() {   // CT10, CT11 e passos 3–9 do roteiro
        comOrcamento(Categoria.ALIMENTACAO);

        assertThat(tipos(service.processar(criada(25000)))).isEmpty();
        assertThat(tipos(service.processar(criada(28000)))).isEmpty();
        assertThat(tipos(service.processar(criada(29000)))).containsExactly(TipoAlerta.PROXIMO_DO_TETO);
        assertThat(tipos(service.processar(criada(25000)))).containsExactly(TipoAlerta.TETO_ESTOURADO);
        assertThat(tipos(service.processar(criada(35000)))).containsExactly(TipoAlerta.GASTO_ALTO);
        assertThat(gasto(Categoria.ALIMENTACAO, YearMonth.of(2026, 11))).isEqualTo(142000);
    }

    @Test
    void puloDiretoGeraTetoEGastoAlto() {   // CT12, RN15
        comOrcamento(Categoria.ALIMENTACAO);
        service.processar(criada(70000));   // 70% sozinha já é GASTO_ALTO; aqui só monta o gasto

        assertThat(tipos(service.processar(criada(40000))))
                .containsExactlyInAnyOrder(TipoAlerta.TETO_ESTOURADO, TipoAlerta.GASTO_ALTO);
    }

    @Test
    void eventoDuplicadoEhIgnorado() {   // CT17, RN18
        comOrcamento(Categoria.ALIMENTACAO);
        TransacaoEvent evento = criada(30000);

        assertThat(tipos(service.processar(evento))).containsExactly(TipoAlerta.GASTO_ALTO);
        assertThat(service.processar(evento)).isEmpty();

        assertThat(gasto(Categoria.ALIMENTACAO, YearMonth.of(2026, 11))).isEqualTo(30000);
    }

    @Test
    void remocaoSubtraiSemGerarAlerta() {   // CT15, RN16
        comOrcamento(Categoria.ALIMENTACAO);
        service.processar(criada(82000));

        List<Alerta> alertas = service.processar(removida(25000));

        assertThat(gasto(Categoria.ALIMENTACAO, YearMonth.of(2026, 11))).isEqualTo(57000);
        assertThat(alertas).isEmpty();
    }

    @Test
    void remocaoTemPisoZero() {   // RN16
        service.processar(criada(10000));

        service.processar(removida(25000));

        assertThat(gasto(Categoria.ALIMENTACAO, YearMonth.of(2026, 11))).isZero();
    }

    @Test
    void remocaoEDepoisNovoCruzamentoGeraNovoAlerta() {   // RN17
        comOrcamento(Categoria.ALIMENTACAO);
        service.processar(criada(85000));               // cruza 80%: PROXIMO_DO_TETO (+ GASTO_ALTO)
        service.processar(removida(20000));             // volta para 65%

        assertThat(tipos(service.processar(criada(20000)))).containsExactly(TipoAlerta.PROXIMO_DO_TETO);
    }

    @Test
    void mesVemDaDataDaTransacao() {   // CT16, RN09
        service.processar(evento(TipoEvento.TRANSACAO_CRIADA, Natureza.DESPESA, Categoria.ALIMENTACAO,
                12000, LocalDate.of(2026, 10, 31)));

        assertThat(gasto(Categoria.ALIMENTACAO, YearMonth.of(2026, 10))).isEqualTo(12000);
        assertThat(gastos).doesNotContainKey(new GastoMensalId(USUARIO, Categoria.ALIMENTACAO, YearMonth.of(2026, 11)));
    }

    @Test
    void marcarComoLidoDeOutroUsuarioEh404() {
        when(alertaRepository.findByIdAndUsuarioId(10L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.marcarComoLido(2L, 10L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void marcarComoLidoEhIdempotente() {   // CT21
        Alerta alerta = new Alerta(USUARIO, TipoAlerta.GASTO_ALTO, Categoria.ALIMENTACAO, YearMonth.of(2026, 11),
                "m", 42L, Instant.EPOCH);
        when(alertaRepository.findByIdAndUsuarioId(10L, USUARIO)).thenReturn(Optional.of(alerta));

        service.marcarComoLido(USUARIO, 10L);
        service.marcarComoLido(USUARIO, 10L);

        assertThat(alerta.isLido()).isTrue();
    }

    private void comOrcamento(Categoria categoria) {
        when(orcamentoRepository.findByUsuarioIdAndCategoria(USUARIO, categoria))
                .thenReturn(Optional.of(new Orcamento(USUARIO, categoria, LIMITE, Instant.EPOCH)));
    }

    private long gasto(Categoria categoria, YearMonth mes) {
        GastoMensal g = gastos.get(new GastoMensalId(USUARIO, categoria, mes));
        assertThat(g).as("gasto_mensal de %s em %s", categoria, mes).isNotNull();
        return g.getTotalCentavos();
    }

    private static List<TipoAlerta> tipos(List<Alerta> alertas) {
        return alertas.stream().map(Alerta::getTipo).toList();
    }

    private static TransacaoEvent criada(long valor) {
        return evento(TipoEvento.TRANSACAO_CRIADA, Natureza.DESPESA, Categoria.ALIMENTACAO, valor, HOJE);
    }

    private static TransacaoEvent removida(long valor) {
        return evento(TipoEvento.TRANSACAO_REMOVIDA, Natureza.DESPESA, Categoria.ALIMENTACAO, valor, HOJE);
    }

    private static TransacaoEvent evento(TipoEvento tipo, Natureza natureza, Categoria categoria,
                                         long valor, LocalDate data) {
        return new TransacaoEvent(UUID.randomUUID(), tipo, 1, Instant.EPOCH, 42L, USUARIO, "Despesa",
                categoria, natureza, valor, data);
    }
}
