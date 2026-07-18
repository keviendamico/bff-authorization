package it.kevien.bff.authorization.exception;

public class NoValidRoleException extends RuntimeException {

    public NoValidRoleException(String username) {
        super("No valid role assigned for user: " + username);
    }
}
