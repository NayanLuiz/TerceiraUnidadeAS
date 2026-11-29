package br.ufrn.pdm.alertas.controllers;

import br.ufrn.pdm.alertas.dto.ErroCampo;
import br.ufrn.pdm.alertas.exceptions.ConflitoException;
import br.ufrn.pdm.alertas.exceptions.RecursoNaoEncontradoException;
import br.ufrn.pdm.alertas.exceptions.RegraNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.List;

/**
 * Converte exceções em Problem Details (RFC 9457, RNF07), com textos em português.
 * Erros internos do Spring MVC (405, 415, 404 de rota...) ficam com o tratamento padrão da classe-mãe.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException e, HttpServletRequest request) {
        return problema(HttpStatus.NOT_FOUND, "Recurso não encontrado", e.getMessage(), request.getRequestURI());
    }

    /** Orçamento já existe para a categoria (RN07, CT22). */
    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException e, HttpServletRequest request) {
        return problema(HttpStatus.CONFLICT, "Conflito", e.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(RegraNegocioException.class)
    ProblemDetail regraNegocio(RegraNegocioException e, HttpServletRequest request) {
        if (e.getCampo() == null) {
            return problema(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage(), request.getRequestURI());
        }
        // Mesmo formato do @Valid: quem chama não precisa saber qual camada recusou.
        return camposInvalidos(List.of(new ErroCampo(e.getCampo(), e.getMensagemCampo())), request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception e, HttpServletRequest request) {
        log.error("Erro inesperado em {}", request.getRequestURI(), e);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
                "Ocorreu um erro inesperado.", request.getRequestURI());
    }

    /** Campos do corpo que falharam no @Valid. Cada um vai na lista "erros". */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ErroCampo> erros = e.getBindingResult().getFieldErrors().stream()
                .map(f -> new ErroCampo(f.getField(),
                        f.getDefaultMessage() == null ? "inválido" : f.getDefaultMessage()))
                .toList();
        return ResponseEntity.badRequest().body(camposInvalidos(erros, caminho(request)));
    }

    /** Header X-Usuario-Id ausente (CT05) e outros erros de binding. */
    @Override
    protected ResponseEntity<Object> handleServletRequestBindingException(ServletRequestBindingException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = e instanceof MissingRequestHeaderException m
                ? "O header " + m.getHeaderName() + " é obrigatório."
                : "Parâmetros da requisição inválidos.";
        return ResponseEntity.badRequest()
                .body(problema(HttpStatus.BAD_REQUEST, "Requisição inválida", detalhe, caminho(request)));
    }

    /** Header, parâmetro ou id com formato errado (ex.: mes=2026-13, X-Usuario-Id=abc, naoLidos=talvez). */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String nome = e.getPropertyName() != null ? e.getPropertyName() : "parâmetro";
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Valor inválido para " + nome + ".", caminho(request)));
    }

    /** JSON malformado ou valor fora do enum (ex.: categoria "MERCADO"). */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Corpo da requisição ilegível ou com valores inválidos.", caminho(request)));
    }

    private static ProblemDetail camposInvalidos(List<ErroCampo> erros, String caminho) {
        ProblemDetail p = problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Um ou mais campos são inválidos.", caminho);
        p.setProperty("erros", erros);
        return p;
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe, String caminho) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detalhe);
        p.setTitle(titulo);
        if (caminho != null) {
            p.setInstance(URI.create(caminho));
        }
        return p;
    }

    private static String caminho(WebRequest request) {
        return request instanceof ServletWebRequest s ? s.getRequest().getRequestURI() : null;
    }
}
