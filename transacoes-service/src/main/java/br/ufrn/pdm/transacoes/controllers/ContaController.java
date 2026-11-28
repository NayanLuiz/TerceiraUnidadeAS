package br.ufrn.pdm.transacoes.controllers;

import br.ufrn.pdm.transacoes.dto.ContaResponse;
import br.ufrn.pdm.transacoes.dto.NovaContaRequest;
import br.ufrn.pdm.transacoes.services.ContaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/contas")
public class ContaController {

    static final String USUARIO = "X-Usuario-Id";

    private final ContaService contaService;

    public ContaController(ContaService contaService) {
        this.contaService = contaService;
    }

    @PostMapping
    public ResponseEntity<ContaResponse> criar(@RequestHeader(USUARIO) Long usuarioId,
                                               @Valid @RequestBody NovaContaRequest request) {
        ContaResponse conta = contaService.criar(usuarioId, request);
        return ResponseEntity.created(URI.create("/contas/" + conta.id())).body(conta);
    }

    @GetMapping
    public List<ContaResponse> listar(@RequestHeader(USUARIO) Long usuarioId) {
        return contaService.listar(usuarioId);
    }
}
