package it.kevien.bff.authorization.api.dto;

import java.time.Instant;
import lombok.Builder;

@Builder
public record TokenResponse(String internalJwt, Instant expiresAt, boolean provisioned) {}
