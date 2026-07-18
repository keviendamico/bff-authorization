package it.kevien.bff.authorization.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtSigner {

    @Value("${jwt.expiration-minutes:15}")
    private int expirationMinutes;

    private final RSAPrivateKey jwtSigningKey;

    public SignedToken sign(UUID sub, String keycloakSub, String preferredUsername, List<String> roles) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds((long) expirationMinutes * 60);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .subject(sub.toString())
            .claim("keycloak_sub", keycloakSub)
            .claim("preferred_username", preferredUsername)
            .claim("roles", roles)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(exp))
            .build();

        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner(jwtSigningKey));
            return new SignedToken(jwt.serialize(), exp);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign internal JWT", e);
        }
    }
}
