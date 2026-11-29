package br.ufrn.pdm.alertas.controllers;

import br.ufrn.pdm.alertas.dto.AlterarOrcamentoRequest;
import br.ufrn.pdm.alertas.dto.NovoOrcamentoRequest;
import br.ufrn.pdm.alertas.dto.OrcamentoResponse;
import br.ufrn.pdm.alertas.services.OrcamentoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/orcamentos")
public class OrcamentoController {

    static final String USUARIO = "X-Usuario-Id";

    private final OrcamentoService orcamentoService;

    public OrcamentoController(OrcamentoService orcamentoService) {
        this.orcamentoService = orcamentoService;
    }

    /** RF09 */
    @PostMapping
    public ResponseEntity<OrcamentoResponse> criar(@RequestHeader(USUARIO) Long usuarioId,
                                                   @Valid @RequestBody NovoOrcamentoRequest request) {
        OrcamentoResponse criado = orcamentoService.criar(usuarioId, request);
        return ResponseEntity.created(URI.create("/orcamentos/" + criado.id())).body(criado);
    }

    /** RF10. Ex.: GET /orcamentos?mes=2026-11 */
    @GetMapping
    public List<OrcamentoResponse> listar(
            @RequestHeader(USUARIO) Long usuarioId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return orcamentoService.listar(usuarioId, mes);
    }

    /** RF11 */
    @PutMapping("/{id}")
    public OrcamentoResponse alterar(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id,
                                     @Valid @RequestBody AlterarOrcamentoRequest request) {
        return orcamentoService.alterarLimite(usuarioId, id, request);
    }

    /** RF11 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id) {
        orcamentoService.remover(usuarioId, id);
        return ResponseEntity.noContent().build();
    }
}
