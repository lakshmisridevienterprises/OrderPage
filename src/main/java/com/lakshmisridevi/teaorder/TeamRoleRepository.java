package com.lakshmisridevi.teaorder;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
interface TeamRoleRepository extends JpaRepository<TeamRole,Long> {
  Optional<TeamRole> findByNormalizedName(String normalizedName);
}

