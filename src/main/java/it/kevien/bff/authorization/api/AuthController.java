package it.kevien.bff.authorization.api;

import it.kevien.bff.authorization.api.dto.RoleDto;
import it.kevien.bff.authorization.api.dto.TokenResponse;
import it.kevien.bff.authorization.service.TokenService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final TokenService tokenService;

    @PostMapping("/token")
    public ResponseEntity<TokenResponse> token(@RequestHeader("Authorization") String authorization) {
        return ResponseEntity.ok(tokenService.exchange(authorization));
    }

    @GetMapping("/users/{id}/roles")
    @PreAuthorize("hasRole('ADMIN') or #id.toString() == authentication.name")
    public ResponseEntity<List<RoleDto>> getUserRoles(@PathVariable UUID id) {
        return ResponseEntity.ok(tokenService.getUserRoles(id));
    }
}
