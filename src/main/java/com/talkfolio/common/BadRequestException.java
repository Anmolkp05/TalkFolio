package com.talkfolio.common;

/** Thrown when a request breaks a business rule. The handler turns it into HTTP 400. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
