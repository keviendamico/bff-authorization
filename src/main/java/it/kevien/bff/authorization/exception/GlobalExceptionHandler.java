package it.kevien.bff.authorization.exception;

import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NoValidRoleException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResponse handleNoValidRole(NoValidRoleException ex) {
        return error(ErrorCode.NO_VALID_ROLE, ex.getMessage());
    }

    @ExceptionHandler(UserDisabledException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResponse handleUserDisabled(UserDisabledException ex) {
        return error(ErrorCode.USER_DISABLED, ex.getMessage());
    }

    @ExceptionHandler(InvalidKeycloakTokenException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse handleInvalidToken(InvalidKeycloakTokenException ex) {
        return error(ErrorCode.INVALID_KEYCLOAK_TOKEN, ex.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        return error(ErrorCode.CONCURRENT_UPDATE, ex.getMessage());
    }

    private ErrorResponse error(ErrorCode code, String message) {
        return ErrorResponse.builder().code(code.name()).message(message).timestamp(Instant.now()).build();
    }
}
