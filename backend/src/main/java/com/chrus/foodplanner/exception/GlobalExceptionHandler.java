package com.chrus.foodplanner.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Global REST exception handler extending Spring's {@link ResponseEntityExceptionHandler}
 * to return consistent RFC 9457 {@link ProblemDetail} error responses.
 * It translates exceptions thrown by the application into HTTP statuses, so controllers do not have to handle errors
 * themselves. The {@code detail} field of the response contains the message for the client.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Handles requests for a resource that does not exist or is not available to the user.
     *
     * @param ex the exception with a message describing the missing resource
     * @return a {@link ProblemDetail} with status 404 (Not Found)
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Resource Not Found");
        return problem;
    }

    /**
     * Handles attempts to save a value that must be unique but is already used.
     *
     * @param ex the exception with a message describing the duplicate value
     * @return a {@link ProblemDetail} with status 409 (Conflict)
     */
    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicateResource(DuplicateResourceException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflict");
        return problem;
    }

    /**
     * Handles invalid input data and operations that are not allowed in the current state.
     *
     * @param ex the exception with a message describing the problem
     * @return a {@link ProblemDetail} with status 400 (Bad Request)
     */
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ProblemDetail handleBadRequest(RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Bad Request");
        return problem;
    }

    /**
     * Handles failed login attempts. The message does not reveal whether the email or the password was wrong.
     *
     * @param ex the exception thrown when the credentials are invalid
     * @return a {@link ProblemDetail} with status 401 (Unauthorized)
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
        );
        problem.setTitle("Unauthorized");
        return problem;
    }

    /**
     * Handles attempts to perform an operation without the required permissions.
     * A default message is used when the exception does not contain one.
     *
     * @param ex the exception thrown when access is denied
     * @return a {@link ProblemDetail} with status 403 (Forbidden)
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        String detail = (ex.getMessage() != null && !ex.getMessage().isBlank())
                ? ex.getMessage()
                : "Access denied.";
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, detail);
        problem.setTitle("Forbidden");
        return problem;
    }

    /**
     * Handles violations of database constraints, for example a duplicate value
     * or an attempt to delete a record that is still in use.
     *
     * @param ex the exception thrown when a database constraint is violated
     * @return a {@link ProblemDetail} with status 409 (Conflict)
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Data conflict: duplicate value or record is still in use."
        );
        problem.setTitle("Conflict");
        return problem;
    }
}