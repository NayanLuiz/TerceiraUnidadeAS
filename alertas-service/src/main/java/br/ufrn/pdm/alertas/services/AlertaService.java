package br.ufrn.pdm.alertas.services;

import br.ufrn.pdm.alertas.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.alertas.messaging.TipoEvento;
import br.ufrn.pdm.alertas.messaging.TransacaoEvent;
import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.GastoMensal;
import br.ufrn.pdm.alertas.models.GastoMensalId;
import br.ufrn.pdm.alertas.repositories.AlertaRepository;
import br.ufrn.pdm.alertas.repositories.EventoProcessadoRepository;
import br.ufrn.pdm.alertas.repositories.GastoMensalRepository;
import br.ufrn.pdm.alertas.repositories.OrcamentoRepository;
import br.ufrn.pdm.alertas.rules.ContextoAvaliacao;
import br.ufrn.pdm.alertas.rules.RegraAlerta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Processa os eventos de transação (RF12, RF13) e atende a API de alertas (RF14, RF15).
 * As regras chegam como List&lt;RegraAlerta&gt;: o Spring injeta todo @Component que implementa a
 * interface. Uma regra nova não muda esta classe (OCP + Strategy, docs/07).
 */
@Service
public class AlertaService {

    private static final Logger log = LoggerFactory.getLogger(AlertaService.class);

    private final List<RegraAlerta> regras;
    private final EventoProcessadoRepository eventoProcessadoRepository;
    private final GastoMensalRepository gastoMensalRepository;
    private final OrcamentoRepository orcamentoRepository;
    private final AlertaRepository alertaRepository;
    private final Clock clock;

    public AlertaService(List<RegraAlerta> regras,
                         EventoProcessadoRepository eventoProcessadoRepository,
                         GastoMensalRepository gastoMensalRepository,
                         OrcamentoRepository orcamentoRepository,
                         AlertaRepository alertaRepository,
                         Clock clock) {
        this.regras = List.copyOf(regras);
        this.eventoProcessadoRepository = eventoProcessadoRepository;
        this.gastoMensalRepository = gastoMensalRepository;
        this.orcamentoRepository = orcamentoRepository;
        this.alertaRepository = alertaRepository;
        this.clock = clock;
    }

    /**
     * Algoritmo de docs/04, numa única transação de banco. Se algo falhar, o rollback desfaz
     * inclusive o registro de idempotência e a mensagem é retentada.
     *
     * @return os alertas gravados (vazio para duplicado, receita, remoção ou categoria sem orçamento)
     */
    @Transactional
    public List<Alerta> processar(TransacaoEvent evento) {
        // 1. Idempotência (RN18)
        if (eventoProcessadoRepository.registrar(evento.eventId(), evento.tipo().name()) == 0) {
            log.info("Evento duplicado ignorado eventId={} tipo={} transacaoId={}",
                    evento.eventId(), evento.tipo(), evento.transacaoId());
            return List.of();
        }
        // 2. Receita não afeta gasto (RN09)
        if (!evento.despesa()) {
            log.info("Receita ignorada eventId={} tipo={} transacaoId={}",
                    evento.eventId(), evento.tipo(), evento.transacaoId());
            return List.of();
        }
        Instant agora = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);

        // 3–6. Atualiza o gasto do mês da data da transação, com piso zero na remoção (RN16)
        GastoMensalId id = new GastoMensalId(evento.usuarioId(), evento.categoria(), evento.anoMes());
        GastoMensal gasto = gastoMensalRepository.findById(id).orElseGet(() -> new GastoMensal(id, agora));
        long totalAntes = gasto.getTotalCentavos();
        long totalDepois = evento.tipo() == TipoEvento.TRANSACAO_CRIADA
                ? totalAntes + evento.valorCentavos()
                : Math.max(0, totalAntes - evento.valorCentavos());
        gasto.atualizarTotal(totalDepois, agora);
        gastoMensalRepository.save(gasto);

        // 7. Regras só para despesa criada em categoria com orçamento (RN11). Remoção não mexe em alertas.
        List<Alerta> alertas = List.of();
        if (evento.tipo() == TipoEvento.TRANSACAO_CRIADA) {
            alertas = orcamentoRepository.findByUsuarioIdAndCategoria(evento.usuarioId(), evento.categoria())
                    .map(o -> avaliarRegras(new ContextoAvaliacao(evento, o, totalAntes, totalDepois, agora)))
                    .orElse(List.of());
        }
        log.info("Evento processado eventId={} tipo={} transacaoId={} categoria={} anoMes={} gasto={}->{} alertas={}",
                evento.eventId(), evento.tipo(), evento.transacaoId(), evento.categoria(), evento.anoMes(),
                totalAntes, totalDepois, alertas.stream().map(Alerta::getTipo).toList());
        return alertas;
    }

    /** Aplica todas as estratégias. Uma despesa pode gerar mais de um alerta (RN15). */
    List<Alerta> avaliarRegras(ContextoAvaliacao ctx) {
        return regras.stream()
                .map(regra -> regra.avaliar(ctx))
                .flatMap(Optional::stream)
                .map(alertaRepository::save)
                .toList();
    }

    /** RF14. Mais recentes primeiro. */
    @Transactional(readOnly = true)
    public List<Alerta> listar(Long usuarioId, boolean somenteNaoLidos) {
        return somenteNaoLidos
                ? alertaRepository.findByUsuarioIdAndLidoFalseOrderByCriadoEmDescIdDesc(usuarioId)
                : alertaRepository.findByUsuarioIdOrderByCriadoEmDescIdDesc(usuarioId);
    }

    /** RF15. Idempotente: marcar de novo não dá erro. */
    @Transactional
    public void marcarComoLido(Long usuarioId, Long id) {
        alertaRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Alerta não encontrado."))
                .marcarComoLido();
    }
}
