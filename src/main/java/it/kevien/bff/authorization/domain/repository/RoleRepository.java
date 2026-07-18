package it.kevien.bff.authorization.domain.repository;

import it.kevien.bff.authorization.domain.entity.RoleEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<RoleEntity, UUID> {

    List<RoleEntity> findByNameIn(Collection<String> names);
}
