package com.staffapp.housekeeping.task;

/**
 * An action is not allowed in the task's current status.
 */
public class InvalidTaskStateException extends RuntimeException {

    public InvalidTaskStateException(String message) {
        super(message);
    }
}
