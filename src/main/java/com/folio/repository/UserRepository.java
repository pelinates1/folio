package com.folio.repository;

import com.folio.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameLower(String usernameLower);

    boolean existsByUsernameLower(String usernameLower);
}
