package br.com.sandbox.payments;

import java.sql.SQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class PaymentErrors {
    @ExceptionHandler(InvalidPaymentException.class)
    ProblemDetail invalid() { return problem(HttpStatus.BAD_REQUEST, "Pedido ou chave de idempotência inválidos."); }

    @ExceptionHandler(PaymentConflictException.class)
    ProblemDetail conflict() { return problem(HttpStatus.CONFLICT, "A chave já está associada a outro pedido."); }

    @ExceptionHandler(PaymentNotFoundException.class)
    ProblemDetail notFound() { return problem(HttpStatus.NOT_FOUND, "Pagamento não encontrado."); }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ProblemDetail> database(DataAccessException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && "55P03".equals(sql.getSQLState())) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "1")
                        .body(problem(HttpStatus.SERVICE_UNAVAILABLE, "Tempo de espera pela transação excedido."));
            }
        }
        return ResponseEntity.internalServerError().body(problem(HttpStatus.INTERNAL_SERVER_ERROR, "Falha ao processar pagamento."));
    }

    private ProblemDetail problem(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}
