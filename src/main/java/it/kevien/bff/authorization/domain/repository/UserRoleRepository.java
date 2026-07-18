package it.kevien.bff.authorization.domain.repository;

import it.kevien.bff.authorization.domain.entity.UserRoleEntity;
import it.kevien.bff.authorization.domain.entity.UserRoleId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, UserRoleId> {

    List<UserRoleEntity> findByUser_Id(UUID userId);
}
