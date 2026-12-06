package com.weatherservices.exception;

/** The client asked for something we cannot serve, e.g. an impossible time frame. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
