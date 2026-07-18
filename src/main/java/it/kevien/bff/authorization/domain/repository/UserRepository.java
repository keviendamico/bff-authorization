package it.kevien.bff.authorization.domain.repository;

import it.kevien.bff.authorization.domain.entity.UserEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByKeycloakSub(String keycloakSub);
}
