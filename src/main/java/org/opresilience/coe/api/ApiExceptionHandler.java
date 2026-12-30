package org.opresilience.coe.api;

import org.opresilience.coe.contract.ContractViolationException;
import org.opresilience.coe.reviewer.InvalidReviewInputException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(InvalidReviewInputException.class)
    public ProblemDetail handleInvalidInput(InvalidReviewInputException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setType(URI.create("https://coe.local/problems/invalid-review-input"));
        problem.setTitle("Invalid review input");
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Request body must be valid JSON matching ReviewRequest."
        );
        problem.setType(URI.create("https://coe.local/problems/malformed-json"));
        problem.setTitle("Malformed review request");
        return problem;
    }

    @ExceptionHandler(ContractViolationException.class)
    public ProblemDetail handleContractViolation(ContractViolationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problem.setType(URI.create("https://coe.local/problems/contract-violation"));
        problem.setTitle("Contract violation");
        return problem;
    }
}
