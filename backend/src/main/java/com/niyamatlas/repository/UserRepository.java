package com.niyamatlas.repository;

import com.niyamatlas.model.Role;
import com.niyamatlas.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByRoleInOrderByNameAsc(Collection<Role> roles);

    List<User> findAllByOrderByNameAsc();
}
