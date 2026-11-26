package com.edufinance.backend.config;

import com.edufinance.backend.service.RegraNegocioException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;

@RestControllerAdvice
public class RegraNegocioHandler {

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<String> tratar(RegraNegocioException e) {
        return ResponseEntity.status(e.getStatus()).body(e.getMessage());
    }

    /**
     * Aluno fechou a página ou parou a resposta do FinBot no meio do stream. A resposta já
     * começou a ser enviada, então não há o que devolver; só evita o erro no log.
     */
    @ExceptionHandler(IOException.class)
    public ResponseEntity<String> tratarIo(IOException e, HttpServletResponse response) throws IOException {
        if (response.isCommitted()) {
            return null;
        }
        throw e;
    }
}
