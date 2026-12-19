package com.example.leavescheduler.repository;

import com.example.leavescheduler.model.Role;
import com.example.leavescheduler.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByActiveTrue();
    List<User> findByRoleInAndActiveTrueOrderByFullName(List<Role> roles);
    List<User> findByManagerOrderByFullName(User manager);
    List<User> findAllByOrderByFullName();
}
