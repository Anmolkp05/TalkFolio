package com.talkfolio.common;

/** Thrown when a user or entry does not exist. The handler turns it into HTTP 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
