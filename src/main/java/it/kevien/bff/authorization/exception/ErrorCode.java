package it.kevien.bff.authorization.exception;

public enum ErrorCode {
    NO_VALID_ROLE,
    USER_DISABLED,
    INVALID_KEYCLOAK_TOKEN,
    CONCURRENT_UPDATE
}
