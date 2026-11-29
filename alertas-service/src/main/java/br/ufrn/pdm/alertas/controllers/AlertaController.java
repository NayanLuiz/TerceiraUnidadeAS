package br.ufrn.pdm.alertas.controllers;

import br.ufrn.pdm.alertas.dto.AlertaResponse;
import br.ufrn.pdm.alertas.services.AlertaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static br.ufrn.pdm.alertas.controllers.OrcamentoController.USUARIO;

@RestController
@RequestMapping("/alertas")
public class AlertaController {

    private final AlertaService alertaService;

    public AlertaController(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    /** RF14. Ex.: GET /alertas?naoLidos=true */
    @GetMapping
    public List<AlertaResponse> listar(@RequestHeader(USUARIO) Long usuarioId,
                                       @RequestParam(defaultValue = "false") boolean naoLidos) {
        return alertaService.listar(usuarioId, naoLidos).stream()
                .map(AlertaResponse::de)
                .toList();
    }

    /** RF15. Idempotente. */
    @PatchMapping("/{id}/lido")
    public ResponseEntity<Void> marcarComoLido(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id) {
        alertaService.marcarComoLido(usuarioId, id);
        return ResponseEntity.noContent().build();
    }
}
