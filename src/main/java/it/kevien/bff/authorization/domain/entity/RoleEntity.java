package it.kevien.bff.authorization.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "roles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Must match a Keycloak realm role name exactly (case-sensitive) to be assignable via role sync.
    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Builder.Default
    @Column(name = "is_system", nullable = false)
    private boolean isSystem = false;

    private String description;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
