package com.challenge.fintual.entrypoints.api;

import com.challenge.fintual.shared.domain.exceptions.DomainException;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * The single translation of exceptions into RFC 9457 {@link ProblemDetail} responses ({@code api.md},
 * "Status codes and errors"; research R9):
 * <ul>
 *   <li>{@link InvalidRequestException} → 400. Framework errors also give 400 through
 *       {@link ResponseEntityExceptionHandler}: unreadable JSON, a missing body, a malformed path id and an
 *       unsupported or missing API version.</li>
 *   <li>{@link NotFoundException} → 404 (unknown investor, account or portfolio id in the path).</li>
 *   <li>{@link DomainException} → 422 (any broken business invariant).</li>
 *   <li>anything else → 500 with a generic detail; the cause is logged, never returned.</li>
 * </ul>
 * Responses never include a stack trace.
 *
 * <p>Logging (NFR-007; research R12): a rejection by the controllers' request checks never reaches a use case,
 * so it is logged here, once, at INFO with the method, the path (which carries the ids) and the reason, never
 * the request body. 404 and 422 rejections are already logged by the use case that threw them, so they are not
 * logged again.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    static final String UNEXPECTED_ERROR_DETAIL = "An unexpected error occurred";

    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidRequestException exception, HttpServletRequest request) {
        LOGGER.info("Request rejected: method={}, path={}, reason={}", request.getMethod(), request.getRequestURI(),
                exception.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(DomainException.class)
    public ProblemDetail handleDomain(DomainException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, exception.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception exception) {
        LOGGER.error("Unexpected error while handling a request", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_DETAIL);
    }
}
