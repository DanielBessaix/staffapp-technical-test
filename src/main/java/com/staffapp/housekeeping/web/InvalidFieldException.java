package com.staffapp.housekeeping.web;

/**
 * A request field breaks a business rule that Bean Validation cannot check. Answered with {@code 400 Bad Request}, in
 * the same shape as a validation error.
 */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
