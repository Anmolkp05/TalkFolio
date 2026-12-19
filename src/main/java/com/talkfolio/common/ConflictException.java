package com.talkfolio.common;

/** Thrown when a request clashes with existing data (e.g. a taken username). The handler turns it into HTTP 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
