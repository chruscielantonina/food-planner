package com.chrus.foodplanner.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when a value that must be unique is already used, for example an email address
 * or a barcode (HTTP 409 Conflict).
 * The message is returned to the client by {@link GlobalExceptionHandler}.
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateResourceException extends RuntimeException {

    /**
     * Creates an exception with a message describing the duplicate value.
     *
     * @param message the message returned to the client
     */
    public DuplicateResourceException(String message) {
        super(message);
    }
}
