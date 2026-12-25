package com.chrus.foodplanner.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when a requested resource cannot be found (HTTP 404 Not Found).
 * For some resources, such as pantry items, it is also thrown when the resource belongs to another user.
 * The message is returned to the client by {@link GlobalExceptionHandler}.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates an exception with a message describing the missing resource.
     *
     * @param message the message returned to the client
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}