package com.lakshmisridevi.teaorder;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

interface SalesUserRepository extends JpaRepository<SalesUser, Long> {
  Optional<SalesUser> findByUsername(String username);
}

