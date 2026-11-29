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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OrcamentoService {

    private final OrcamentoRepository orcamentoRepository;
    private final GastoMensalRepository gastoMensalRepository;
    private final Clock clock;

    public OrcamentoService(OrcamentoRepository orcamentoRepository,
                            GastoMensalRepository gastoMensalRepository,
                            Clock clock) {
        this.orcamentoRepository = orcamentoRepository;
        this.gastoMensalRepository = gastoMensalRepository;
        this.clock = clock;
    }

    /**
     * RF09. Um orçamento por categoria (RN07, 409) e nunca para SALARIO (RN08, 400).
     * A resposta já traz o gasto do mês atual, mesmo de despesas anteriores ao orçamento (RN10).
     */
    public OrcamentoResponse criar(Long usuarioId, NovoOrcamentoRequest dados) {
        Categoria categoria = dados.categoria();
        if (categoria == Categoria.SALARIO) {
            throw new RegraNegocioException("categoria", "não aceita orçamento para SALARIO");
        }
        validarLimite(dados.limiteCentavos());
        if (orcamentoRepository.existsByUsuarioIdAndCategoria(usuarioId, categoria)) {
            throw conflito(categoria);
        }
        Orcamento salvo;
        try {
            salvo = orcamentoRepository.saveAndFlush(
                    new Orcamento(usuarioId, categoria, dados.limiteCentavos(), agora()));
        } catch (DataIntegrityViolationException e) {
            // Dois POST simultâneos: a UNIQUE (usuario_id, categoria) barra o segundo.
            throw conflito(categoria);
        }
        return OrcamentoResponse.de(salvo, gasto(usuarioId, categoria, mesAtual()));
    }

    /** RF10. Gasto do mês informado (padrão: mês atual), 0 se não houver despesa. */
    @Transactional(readOnly = true)
    public List<OrcamentoResponse> listar(Long usuarioId, YearMonth mes) {
        YearMonth anoMes = mes != null ? mes : mesAtual();
        Map<Categoria, Long> gastos = gastoMensalRepository
                .findByIdUsuarioIdAndIdAnoMes(usuarioId, anoMes.toString()).stream()
                .collect(Collectors.toMap(g -> g.getId().getCategoria(), GastoMensal::getTotalCentavos));
        return orcamentoRepository.findByUsuarioIdOrderByCategoriaAsc(usuarioId).stream()
                .map(o -> OrcamentoResponse.de(o, gastos.getOrDefault(o.getCategoria(), 0L)))
                .toList();
    }

    /** RF11. Não gera nem apaga alertas. */
    @Transactional
    public OrcamentoResponse alterarLimite(Long usuarioId, Long id, AlterarOrcamentoRequest dados) {
        validarLimite(dados.limiteCentavos());
        Orcamento orcamento = buscar(usuarioId, id);
        orcamento.alterarLimite(dados.limiteCentavos());
        return OrcamentoResponse.de(orcamento, gasto(usuarioId, orcamento.getCategoria(), mesAtual()));
    }

    /** RF11. Gasto mensal e alertas já gerados ficam. */
    @Transactional
    public void remover(Long usuarioId, Long id) {
        orcamentoRepository.delete(buscar(usuarioId, id));
    }

    private Orcamento buscar(Long usuarioId, Long id) {
        return orcamentoRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orçamento não encontrado."));
    }

    private long gasto(Long usuarioId, Categoria categoria, YearMonth mes) {
        return gastoMensalRepository.findById(new GastoMensalId(usuarioId, categoria, mes))
                .map(GastoMensal::getTotalCentavos)
                .orElse(0L);
    }

    private static void validarLimite(Long limiteCentavos) {
        if (limiteCentavos == null || limiteCentavos <= 0) {
            throw new RegraNegocioException("limiteCentavos", "deve ser maior que zero");
        }
    }

    private static ConflitoException conflito(Categoria categoria) {
        return new ConflitoException("Já existe orçamento para a categoria " + categoria + ".");
    }

    private YearMonth mesAtual() {
        return YearMonth.now(clock);
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
