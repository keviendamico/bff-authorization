package it.kevien.bff.authorization.exception;

public class InvalidKeycloakTokenException extends RuntimeException {

    public InvalidKeycloakTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
