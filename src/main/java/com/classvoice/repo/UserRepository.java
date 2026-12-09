package com.classvoice.repo;

import com.classvoice.domain.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    boolean existsByRole_Name(String roleName);

    java.util.List<User> findByRole_NameOrderByUsernameAsc(String roleName);

    java.util.List<User> findByRole_NameAndDepartment_IdOrderByUsernameAsc(String roleName, Long departmentId);

    java.util.List<User> findByRole_NameAndStatusOrderByUsernameAsc(String roleName, com.classvoice.domain.UserStatus status);

    long countByRole_NameAndStatus(String roleName, com.classvoice.domain.UserStatus status);
}
