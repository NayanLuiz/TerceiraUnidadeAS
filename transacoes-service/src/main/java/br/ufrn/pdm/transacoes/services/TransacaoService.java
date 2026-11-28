package br.ufrn.pdm.transacoes.services;

import br.ufrn.pdm.transacoes.dto.NovaTransacaoRequest;
import br.ufrn.pdm.transacoes.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.transacoes.exceptions.RegraNegocioException;
import br.ufrn.pdm.transacoes.messaging.EventPublisher;
import br.ufrn.pdm.transacoes.messaging.TransacaoEvent;
import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Transacao;
import br.ufrn.pdm.transacoes.repositories.ContaRepository;
import br.ufrn.pdm.transacoes.repositories.TransacaoRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Regras das transações (RN01–RN04) e publicação dos eventos (RF07, RF08).
 *
 * <p>Os métodos que escrevem não são {@code @Transactional} de propósito: o
 * {@code save}/{@code delete} do repository faz o commit na própria transação e
 * só depois o evento é publicado. Assim nunca sai evento de algo que não foi salvo (docs/04).
 */
@Service
public class TransacaoService {

    static final int DESCRICAO_MAX = 120;

    private final TransacaoRepository transacaoRepository;
    private final ContaRepository contaRepository;
    private final EventPublisher eventPublisher;   // abstração, não RabbitTemplate (DIP)
    private final Clock clock;

    public TransacaoService(TransacaoRepository transacaoRepository,
                            ContaRepository contaRepository,
                            EventPublisher eventPublisher,
                            Clock clock) {
        this.transacaoRepository = transacaoRepository;
        this.contaRepository = contaRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /** RF03 + RF07: valida, salva (commit) e depois publica TRANSACAO_CRIADA. */
    public Transacao criar(Long usuarioId, NovaTransacaoRequest dados) {
        if (dados.valorCentavos() == null || dados.valorCentavos() <= 0) {
            throw new RegraNegocioException("valorCentavos", "deve ser maior que zero");                 // RN01
        }
        String descricao = dados.descricao() == null ? "" : dados.descricao().strip();
        if (descricao.isEmpty() || descricao.length() > DESCRICAO_MAX) {
            throw new RegraNegocioException("descricao", "deve ter de 1 a " + DESCRICAO_MAX + " caracteres"); // RN02
        }
        if (dados.natureza() == null) {
            throw new RegraNegocioException("natureza", "é obrigatória");
        }
        if (dados.categoria() == null) {
            throw new RegraNegocioException("categoria", "é obrigatória");
        }
        if (dados.data() == null) {
            throw new RegraNegocioException("data", "é obrigatória");
        }
        if (dados.data().isAfter(LocalDate.now(clock))) {
            throw new RegraNegocioException("data", "não pode ser futura");                              // RN03
        }
        if (dados.contaId() == null) {
            throw new RegraNegocioException("contaId", "é obrigatório");
        }
        if (contaRepository.findByIdAndUsuarioId(dados.contaId(), usuarioId).isEmpty()) {
            throw new RecursoNaoEncontradoException("Conta não encontrada.");                            // RN04
        }

        Instant agora = agora();
        Transacao salva = transacaoRepository.save(new Transacao(
                usuarioId, dados.contaId(), descricao, dados.valorCentavos(),
                dados.natureza(), dados.categoria(), dados.data(), agora));

        eventPublisher.publicar(TransacaoEvent.criada(salva, agora));
        return salva;
    }

    /** RF04. Sem mês, usa o mês atual. contaId e categoria nulos não filtram. */
    public List<Transacao> listar(Long usuarioId, YearMonth mes, Long contaId, Categoria categoria) {
        YearMonth alvo = mes != null ? mes : YearMonth.now(clock);
        return transacaoRepository.listar(usuarioId, alvo.atDay(1), alvo.atEndOfMonth(), contaId, categoria);
    }

    /** RF05. Transação de outro usuário responde como inexistente. */
    public Transacao buscar(Long usuarioId, Long id) {
        return transacaoRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Transação não encontrada."));
    }

    /**
     * RF06 + RF08: remove (commit) e depois publica TRANSACAO_REMOVIDA com os valores removidos.
     *
     * <p>Só publica se esta chamada apagou a linha. Com dois DELETE simultâneos (toque duplo no app),
     * os dois passam pelo {@code buscar}, mas só um apaga: o outro recebe 404 e não gera um segundo
     * evento, que faria o alertas-service subtrair o gasto duas vezes.
     */
    public void remover(Long usuarioId, Long id) {
        Transacao transacao = buscar(usuarioId, id);
        if (transacaoRepository.removerDoUsuario(id, usuarioId) == 0) {
            throw new RecursoNaoEncontradoException("Transação não encontrada.");
        }
        eventPublisher.publicar(TransacaoEvent.removida(transacao, agora()));
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
