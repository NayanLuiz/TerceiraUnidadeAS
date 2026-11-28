package br.ufrn.pdm.transacoes.services;

import br.ufrn.pdm.transacoes.dto.ContaResponse;
import br.ufrn.pdm.transacoes.dto.NovaContaRequest;
import br.ufrn.pdm.transacoes.exceptions.RegraNegocioException;
import br.ufrn.pdm.transacoes.models.Conta;
import br.ufrn.pdm.transacoes.repositories.ContaRepository;
import br.ufrn.pdm.transacoes.repositories.MovimentoConta;
import br.ufrn.pdm.transacoes.repositories.TransacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ContaService {

    static final int NOME_MAX = 60;

    private final ContaRepository contaRepository;
    private final TransacaoRepository transacaoRepository;
    private final Clock clock;

    public ContaService(ContaRepository contaRepository,
                        TransacaoRepository transacaoRepository,
                        Clock clock) {
        this.contaRepository = contaRepository;
        this.transacaoRepository = transacaoRepository;
        this.clock = clock;
    }

    /** RF01. Saldo inicial pode ser zero ou negativo (RN05). */
    public ContaResponse criar(Long usuarioId, NovaContaRequest dados) {
        String nome = dados.nome() == null ? "" : dados.nome().strip();
        if (nome.isEmpty() || nome.length() > NOME_MAX) {
            throw new RegraNegocioException("nome", "deve ter de 1 a " + NOME_MAX + " caracteres");
        }
        if (dados.tipo() == null) {
            throw new RegraNegocioException("tipo", "é obrigatório");
        }
        if (dados.saldoInicialCentavos() == null) {
            throw new RegraNegocioException("saldoInicialCentavos", "é obrigatório");
        }
        Instant agora = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Conta salva = contaRepository.save(
                new Conta(usuarioId, nome, dados.tipo(), dados.saldoInicialCentavos(), agora));
        return ContaResponse.de(salva, 0);
    }

    /** RF02. Saldo atual = saldo inicial + receitas − despesas (RN06), ordenado por nome. */
    @Transactional(readOnly = true)
    public List<ContaResponse> listar(Long usuarioId) {
        Map<Long, Long> movimentos = transacaoRepository.movimentoPorConta(usuarioId).stream()
                .collect(Collectors.toMap(MovimentoConta::contaId, MovimentoConta::movimentoCentavos));
        return contaRepository.findByUsuarioIdOrderByNomeAsc(usuarioId).stream()
                .map(c -> ContaResponse.de(c, movimentos.getOrDefault(c.getId(), 0L)))
                .toList();
    }
}
