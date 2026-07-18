package it.kevien.bff.authorization.exception;

public class UserDisabledException extends RuntimeException {

    public UserDisabledException(String username) {
        super("User is disabled: " + username);
    }
}
