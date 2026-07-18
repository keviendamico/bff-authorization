package it.kevien.bff.authorization.service;

import it.kevien.bff.authorization.api.dto.RoleDto;
import it.kevien.bff.authorization.api.dto.TokenResponse;
import it.kevien.bff.authorization.config.JwtSigner;
import it.kevien.bff.authorization.config.SignedToken;
import it.kevien.bff.authorization.domain.entity.RoleEntity;
import it.kevien.bff.authorization.domain.entity.UserEntity;
import it.kevien.bff.authorization.domain.entity.UserRoleEntity;
import it.kevien.bff.authorization.domain.entity.UserRoleId;
import it.kevien.bff.authorization.domain.repository.RoleRepository;
import it.kevien.bff.authorization.domain.repository.UserRepository;
import it.kevien.bff.authorization.domain.repository.UserRoleRepository;
import it.kevien.bff.authorization.exception.InvalidKeycloakTokenException;
import it.kevien.bff.authorization.exception.NoValidRoleException;
import it.kevien.bff.authorization.exception.UserDisabledException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class TokenService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final JwtDecoder keycloakJwtDecoder;
    private final JwtSigner jwtSigner;

    public TokenResponse exchange(String bearerToken) {
        log.debug("Received /auth/token exchange request");

        Jwt kcJwt = validateKeycloakToken(bearerToken);
        String keycloakSub = kcJwt.getSubject();
        log.debug("Keycloak access token validated, keycloakSub={}", keycloakSub);

        String preferredUsername = kcJwt.getClaimAsString("preferred_username");
        String email = kcJwt.getClaimAsString("email");
        List<String> kcRoles = extractKcRoles(kcJwt);

        Optional<UserEntity> existing = userRepository.findByKeycloakSub(keycloakSub);
        boolean provisioned = existing.isEmpty();

        UserEntity user = existing.map(e -> {
                e.setUsername(preferredUsername);
                e.setEmail(email);
                e.setUpdatedAt(Instant.now());
                return e;
            })
            .orElseGet(() -> userRepository.save(UserEntity.builder()
                .keycloakSub(keycloakSub).username(preferredUsername).email(email)
                .createdAt(Instant.now()).updatedAt(Instant.now()).build()));

        log.debug("Autoprovisioning outcome for keycloakSub={}: provisioned={}", keycloakSub, provisioned);

        if (!user.isActive()) {
            log.debug("Rejecting exchange, user {} is disabled", user.getUsername());
            throw new UserDisabledException(user.getUsername());
        }

        List<String> assignedRoles = syncRoles(user, kcRoles);
        if (assignedRoles.isEmpty()) {
            log.debug("Rejecting exchange, no valid role for user {}", user.getUsername());
            throw new NoValidRoleException(user.getUsername());
        }

        SignedToken signed = jwtSigner.sign(user.getId(), keycloakSub, preferredUsername, assignedRoles);
        log.debug("Internal JWT issued for user {}, expiresAt={}", user.getUsername(), signed.expiresAt());

        return TokenResponse.builder()
            .internalJwt(signed.token())
            .expiresAt(signed.expiresAt())
            .provisioned(provisioned)
            .build();
    }

    @Transactional(readOnly = true)
    public List<RoleDto> getUserRoles(UUID id) {
        UserEntity user = userRepository.findById(id).orElseThrow();
        return userRoleRepository.findByUser_Id(user.getId()).stream()
            .map(UserRoleEntity::getRole)
            .map(role -> new RoleDto(role.getId(), role.getName(), role.getDescription()))
            .toList();
    }

    // Matches kcRoles against RoleEntity by name, inserts new user_roles, deletes revoked ones,
    // and returns the resulting assigned role names. Keycloak roles with no internal match are ignored (log WARN).
    private List<String> syncRoles(UserEntity user, List<String> kcRoles) {
        List<RoleEntity> matchedRoles = roleRepository.findByNameIn(kcRoles);
        Set<String> matchedNames = matchedRoles.stream().map(RoleEntity::getName).collect(Collectors.toSet());
        kcRoles.stream()
            .filter(name -> !matchedNames.contains(name))
            .forEach(name -> log.warn("Keycloak role '{}' has no matching internal role, ignoring", name));

        List<UserRoleEntity> currentAssignments = userRoleRepository.findByUser_Id(user.getId());
        Set<UUID> currentRoleIds = currentAssignments.stream()
            .map(ur -> ur.getId().getRoleId())
            .collect(Collectors.toSet());
        Set<UUID> targetRoleIds = matchedRoles.stream().map(RoleEntity::getId).collect(Collectors.toSet());

        List<UserRoleEntity> toRemove = currentAssignments.stream()
            .filter(ur -> !targetRoleIds.contains(ur.getId().getRoleId()))
            .toList();
        userRoleRepository.deleteAll(toRemove);

        Instant now = Instant.now();
        List<UserRoleEntity> toAdd = matchedRoles.stream()
            .filter(role -> !currentRoleIds.contains(role.getId()))
            .map(role -> UserRoleEntity.builder()
                .id(new UserRoleId(user.getId(), role.getId()))
                .user(user)
                .role(role)
                .grantedAt(now)
                .build())
            .toList();
        userRoleRepository.saveAll(toAdd);

        return matchedRoles.stream().map(RoleEntity::getName).toList();
    }

    private Jwt validateKeycloakToken(String bearerToken) {
        String token = bearerToken.startsWith("Bearer ") ? bearerToken.substring(7) : bearerToken;
        try {
            return keycloakJwtDecoder.decode(token);
        } catch (JwtException e) {
            throw new InvalidKeycloakTokenException("Invalid Keycloak token", e);
        }
    }

    private List<String> extractKcRoles(Jwt kcJwt) {
        Map<String, Object> realmAccess = kcJwt.getClaimAsMap("realm_access");
        if (realmAccess == null) {
            return List.of();
        }
        Object roles = realmAccess.get("roles");
        return roles instanceof List<?> list ? list.stream().map(Object::toString).toList() : List.of();
    }
}
