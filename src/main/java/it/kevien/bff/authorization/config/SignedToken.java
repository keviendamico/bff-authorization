package it.kevien.bff.authorization.config;

import java.time.Instant;

public record SignedToken(String token, Instant expiresAt) {}
