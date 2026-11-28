package br.ufrn.pdm.transacoes.controllers;

import br.ufrn.pdm.transacoes.dto.NovaTransacaoRequest;
import br.ufrn.pdm.transacoes.dto.TransacaoResponse;
import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.services.TransacaoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.YearMonth;
import java.util.List;

import static br.ufrn.pdm.transacoes.controllers.ContaController.USUARIO;

@RestController
@RequestMapping("/transacoes")
public class TransacaoController {

    private final TransacaoService transacaoService;

    public TransacaoController(TransacaoService transacaoService) {
        this.transacaoService = transacaoService;
    }

    /** RF03. Publica TRANSACAO_CRIADA; a resposta não depende do alertas-service. */
    @PostMapping
    public ResponseEntity<TransacaoResponse> criar(@RequestHeader(USUARIO) Long usuarioId,
                                                   @Valid @RequestBody NovaTransacaoRequest request) {
        TransacaoResponse criada = TransacaoResponse.de(transacaoService.criar(usuarioId, request));
        return ResponseEntity.created(URI.create("/transacoes/" + criada.id())).body(criada);
    }

    /** RF04. Ex.: GET /transacoes?mes=2026-11&contaId=1&categoria=ALIMENTACAO */
    @GetMapping
    public List<TransacaoResponse> listar(
            @RequestHeader(USUARIO) Long usuarioId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes,
            @RequestParam(required = false) Long contaId,
            @RequestParam(required = false) Categoria categoria) {
        return transacaoService.listar(usuarioId, mes, contaId, categoria).stream()
                .map(TransacaoResponse::de)
                .toList();
    }

    /** RF05 */
    @GetMapping("/{id}")
    public TransacaoResponse buscar(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id) {
        return TransacaoResponse.de(transacaoService.buscar(usuarioId, id));
    }

    /** RF06. Publica TRANSACAO_REMOVIDA. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id) {
        transacaoService.remover(usuarioId, id);
        return ResponseEntity.noContent().build();
    }
}
