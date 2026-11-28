package br.ufrn.pdm.transacoes.services;

import br.ufrn.pdm.transacoes.dto.NovaTransacaoRequest;
import br.ufrn.pdm.transacoes.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.transacoes.exceptions.RegraNegocioException;
import br.ufrn.pdm.transacoes.messaging.FakeEventPublisher;
import br.ufrn.pdm.transacoes.messaging.TipoEvento;
import br.ufrn.pdm.transacoes.messaging.TransacaoEvent;
import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Conta;
import br.ufrn.pdm.transacoes.models.Natureza;
import br.ufrn.pdm.transacoes.models.TipoConta;
import br.ufrn.pdm.transacoes.models.Transacao;
import br.ufrn.pdm.transacoes.repositories.ContaRepository;
import br.ufrn.pdm.transacoes.repositories.TransacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransacaoServiceTest {

    private static final Long USUARIO = 1L;
    private static final Long CONTA = 10L;
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** "Hoje" nos testes: 28/11/2026 às 11h em São Paulo. */
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-28T14:00:00Z"), FUSO);
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 28);

    private TransacaoRepository transacaoRepository;
    private ContaRepository contaRepository;
    private FakeEventPublisher publisher;
    private TransacaoService service;

    @BeforeEach
    void setUp() {
        transacaoRepository = mock(TransacaoRepository.class);
        contaRepository = mock(ContaRepository.class);
        publisher = new FakeEventPublisher();
        service = new TransacaoService(transacaoRepository, contaRepository, publisher, RELOGIO);

        Conta conta = new Conta(USUARIO, "Nubank", TipoConta.CORRENTE, 0, Instant.EPOCH);
        when(contaRepository.findByIdAndUsuarioId(CONTA, USUARIO)).thenReturn(Optional.of(conta));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(inv -> comId(inv.getArgument(0), 42L));
    }

    @Test
    void criarSalvaEPublicaTransacaoCriadaComOsDadosDaTransacao() {
        Transacao criada = service.criar(USUARIO, despesa(29000, HOJE));

        assertThat(criada.getId()).isEqualTo(42L);
        assertThat(criada.getUsuarioId()).isEqualTo(USUARIO);
        assertThat(publisher.publicados()).hasSize(1);
        TransacaoEvent evento = publisher.publicados().getFirst();
        assertThat(evento.eventId()).isNotNull();
        assertThat(evento.tipo()).isEqualTo(TipoEvento.TRANSACAO_CRIADA);
        assertThat(evento.versao()).isEqualTo(1);
        assertThat(evento.ocorridoEm()).isEqualTo(Instant.parse("2026-11-28T14:00:00Z"));
        assertThat(evento.transacaoId()).isEqualTo(42L);
        assertThat(evento.usuarioId()).isEqualTo(USUARIO);
        assertThat(evento.descricao()).isEqualTo("Supermercado");
        assertThat(evento.categoria()).isEqualTo(Categoria.ALIMENTACAO);
        assertThat(evento.natureza()).isEqualTo(Natureza.DESPESA);
        assertThat(evento.valorCentavos()).isEqualTo(29000);
        assertThat(evento.data()).isEqualTo(HOJE);
    }

    @Test
    void criarRemoveEspacosDaDescricao() {
        Transacao criada = service.criar(USUARIO, new NovaTransacaoRequest(
                CONTA, "  Feira  ", 100L, Natureza.DESPESA, Categoria.ALIMENTACAO, HOJE));

        assertThat(criada.getDescricao()).isEqualTo("Feira");
    }

    @Test
    void valorZeroOuNegativoEhRecusadoSemSalvarNemPublicar() {   // RN01, CT02
        assertThatThrownBy(() -> service.criar(USUARIO, despesa(0, HOJE)))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> service.criar(USUARIO, despesa(-5, HOJE)))
                .isInstanceOf(RegraNegocioException.class);

        verify(transacaoRepository, never()).save(any());
        assertThat(publisher.publicados()).isEmpty();
    }

    @Test
    void descricaoVaziaOuLongaDemaisEhRecusada() {   // RN02
        assertThatThrownBy(() -> service.criar(USUARIO, comDescricao("   ")))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> service.criar(USUARIO, comDescricao("x".repeat(121))))
                .isInstanceOf(RegraNegocioException.class);

        assertThat(service.criar(USUARIO, comDescricao("x".repeat(120))).getDescricao()).hasSize(120);
    }

    @Test
    void dataFuturaEhRecusadaMasHojeEhAceito() {   // RN03, CT03
        assertThatThrownBy(() -> service.criar(USUARIO, despesa(100, HOJE.plusDays(1))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("futura");

        assertThat(service.criar(USUARIO, despesa(100, HOJE)).getData()).isEqualTo(HOJE);
    }

    @Test
    void contaDeOutroUsuarioOuInexistenteRespondeComoNaoEncontrada() {   // RN04, CT04
        when(contaRepository.findByIdAndUsuarioId(CONTA, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.criar(2L, despesa(100, HOJE)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(transacaoRepository, never()).save(any());
        assertThat(publisher.publicados()).isEmpty();
    }

    @Test
    void publicaSoDepoisDeSalvar() {
        FakeEventPublisher espiao = new FakeEventPublisher() {
            @Override
            public void publicar(TransacaoEvent evento) {
                // Quando o evento sai, o save (e o commit dele) já aconteceu.
                verify(transacaoRepository).save(any(Transacao.class));
                super.publicar(evento);
            }
        };
        service = new TransacaoService(transacaoRepository, contaRepository, espiao, RELOGIO);

        service.criar(USUARIO, despesa(100, HOJE));

        assertThat(espiao.publicados()).hasSize(1);
    }

    @Test
    void removerApagaEPublicaTransacaoRemovidaComOsValoresDaTransacao() {
        Transacao existente = comId(new Transacao(USUARIO, CONTA, "Supermercado", 29000,
                Natureza.DESPESA, Categoria.ALIMENTACAO, HOJE, Instant.EPOCH), 42L);
        when(transacaoRepository.findByIdAndUsuarioId(42L, USUARIO)).thenReturn(Optional.of(existente));
        when(transacaoRepository.removerDoUsuario(42L, USUARIO)).thenReturn(1);

        service.remover(USUARIO, 42L);

        InOrder ordem = inOrder(transacaoRepository);
        ordem.verify(transacaoRepository).removerDoUsuario(42L, USUARIO);
        TransacaoEvent evento = publisher.publicados().getFirst();
        assertThat(evento.tipo()).isEqualTo(TipoEvento.TRANSACAO_REMOVIDA);
        assertThat(evento.transacaoId()).isEqualTo(42L);
        assertThat(evento.valorCentavos()).isEqualTo(29000);
        assertThat(evento.categoria()).isEqualTo(Categoria.ALIMENTACAO);
        assertThat(evento.data()).isEqualTo(HOJE);
    }

    @Test
    void removerTransacaoDeOutroUsuarioRespondeComoNaoEncontrada() {
        when(transacaoRepository.findByIdAndUsuarioId(42L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(2L, 42L)).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(transacaoRepository, never()).removerDoUsuario(any(), any());
        assertThat(publisher.publicados()).isEmpty();
    }

    @Test
    void segundoDeleteSimultaneoRespondeNaoEncontradaSemPublicarDeNovo() {
        // Os dois DELETE acharam a transação no buscar, mas a linha já foi apagada pelo outro.
        Transacao existente = comId(new Transacao(USUARIO, CONTA, "Supermercado", 29000,
                Natureza.DESPESA, Categoria.ALIMENTACAO, HOJE, Instant.EPOCH), 42L);
        when(transacaoRepository.findByIdAndUsuarioId(42L, USUARIO)).thenReturn(Optional.of(existente));
        when(transacaoRepository.removerDoUsuario(42L, USUARIO)).thenReturn(0);

        assertThatThrownBy(() -> service.remover(USUARIO, 42L)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(publisher.publicados()).isEmpty();
    }

    @Test
    void criadaEmDaTransacaoEOcorridoEmDoEventoSaoOMesmoInstante() {
        Transacao salva = service.criar(USUARIO, despesa(100, HOJE));

        assertThat(publisher.publicados().getFirst().ocorridoEm()).isEqualTo(salva.getCriadaEm());
    }

    @Test
    void regraDeCampoIndicaQualCampoFalhou() {
        assertThatThrownBy(() -> service.criar(USUARIO, despesa(100, HOJE.plusDays(1))))
                .isInstanceOfSatisfying(RegraNegocioException.class, e -> {
                    assertThat(e.getCampo()).isEqualTo("data");
                    assertThat(e.getMensagemCampo()).isEqualTo("não pode ser futura");
                });
    }

    @Test
    void listarSemMesUsaOMesAtualDoRelogio() {
        when(transacaoRepository.listar(USUARIO, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null))
                .thenReturn(List.of());

        service.listar(USUARIO, null, null, null);

        verify(transacaoRepository).listar(USUARIO, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null);
    }

    @Test
    void listarComMesUsaDoPrimeiroAoUltimoDiaEPassaOsFiltros() {
        service.listar(USUARIO, YearMonth.of(2026, 2), CONTA, Categoria.LAZER);

        verify(transacaoRepository).listar(USUARIO, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28),
                CONTA, Categoria.LAZER);
    }

    private static NovaTransacaoRequest despesa(long valor, LocalDate data) {
        return new NovaTransacaoRequest(CONTA, "Supermercado", valor, Natureza.DESPESA, Categoria.ALIMENTACAO, data);
    }

    private static NovaTransacaoRequest comDescricao(String descricao) {
        return new NovaTransacaoRequest(CONTA, descricao, 100L, Natureza.DESPESA, Categoria.ALIMENTACAO, HOJE);
    }

    /** Simula o id gerado pelo banco no save. */
    private static Transacao comId(Transacao t, Long id) {
        ReflectionTestUtils.setField(t, "id", id);
        return t;
    }
}
