package com.staffapp.housekeeping.web;

/**
 * A resource does not exist in the current establishment. Thrown both for unknown ids and for resources of another
 * establishment, so that their existence is never disclosed. Answered with {@code 404 Not Found}.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
