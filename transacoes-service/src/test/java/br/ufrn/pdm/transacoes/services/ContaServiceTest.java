package br.ufrn.pdm.transacoes.services;

import br.ufrn.pdm.transacoes.dto.ContaResponse;
import br.ufrn.pdm.transacoes.dto.NovaContaRequest;
import br.ufrn.pdm.transacoes.exceptions.RegraNegocioException;
import br.ufrn.pdm.transacoes.models.Conta;
import br.ufrn.pdm.transacoes.models.TipoConta;
import br.ufrn.pdm.transacoes.repositories.ContaRepository;
import br.ufrn.pdm.transacoes.repositories.MovimentoConta;
import br.ufrn.pdm.transacoes.repositories.TransacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContaServiceTest {

    private ContaRepository contaRepository;
    private TransacaoRepository transacaoRepository;
    private ContaService service;

    @BeforeEach
    void setUp() {
        contaRepository = mock(ContaRepository.class);
        transacaoRepository = mock(TransacaoRepository.class);
        service = new ContaService(contaRepository, transacaoRepository,
                Clock.fixed(Instant.parse("2026-11-28T14:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void criarDevolveSaldoAtualIgualAoInicial() {   // CT01
        when(contaRepository.save(any(Conta.class))).thenAnswer(inv -> comId(inv.getArgument(0), 1L));

        ContaResponse conta = service.criar(1L, new NovaContaRequest(" Nubank ", TipoConta.CORRENTE, 150000L));

        assertThat(conta).isEqualTo(new ContaResponse(1L, "Nubank", TipoConta.CORRENTE, 150000, 150000));
    }

    @Test
    void saldoInicialPodeSerNegativo() {   // RN05
        when(contaRepository.save(any(Conta.class))).thenAnswer(inv -> comId(inv.getArgument(0), 1L));

        assertThat(service.criar(1L, new NovaContaRequest("Cartão", TipoConta.CARTEIRA, -500L))
                .saldoAtualCentavos()).isEqualTo(-500);
    }

    @Test
    void nomeVazioOuLongoDemaisEhRecusado() {   // RN05
        assertThatThrownBy(() -> service.criar(1L, new NovaContaRequest(" ", TipoConta.CORRENTE, 0L)))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> service.criar(1L, new NovaContaRequest("x".repeat(61), TipoConta.CORRENTE, 0L)))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void listarSomaReceitasESubtraiDespesasDeCadaConta() {   // RN06, CT06
        Conta nubank = comId(new Conta(1L, "Nubank", TipoConta.CORRENTE, 1000, Instant.EPOCH), 1L);
        Conta carteira = comId(new Conta(1L, "Carteira", TipoConta.CARTEIRA, 200, Instant.EPOCH), 2L);
        when(contaRepository.findByUsuarioIdOrderByNomeAsc(1L)).thenReturn(List.of(carteira, nubank));
        // Nubank: receita 500 e despesa 200. Carteira não tem transações.
        when(transacaoRepository.movimentoPorConta(1L)).thenReturn(List.of(new MovimentoConta(1L, 300L)));

        List<ContaResponse> contas = service.listar(1L);

        assertThat(contas).extracting(ContaResponse::nome).containsExactly("Carteira", "Nubank");
        assertThat(contas).extracting(ContaResponse::saldoAtualCentavos).containsExactly(200L, 1300L);
    }

    private static Conta comId(Conta c, Long id) {
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }
}
