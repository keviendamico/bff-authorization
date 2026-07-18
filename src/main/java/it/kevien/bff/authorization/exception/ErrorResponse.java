package it.kevien.bff.authorization.exception;

import java.time.Instant;
import lombok.Builder;

@Builder
public record ErrorResponse(String code, String message, Instant timestamp) {}
