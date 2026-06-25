package com.careeros.domain.user.repository;

import com.careeros.domain.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import com.careeros.domain.user.entity.UserStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JpaUserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByEmailAndStatusNot(String email, UserStatus status);

    @Query("SELECT u FROM User u WHERE " +
           "(:lastId IS NULL OR u.id < :lastId) " +
           "AND (:status IS NULL OR u.status = :status) " +
           "AND (:keyword IS NULL OR LOWER(u.name) LIKE LOWER(:keyword) OR LOWER(u.email) LIKE LOWER(:keyword)) " +
           "ORDER BY u.id DESC")
    List<User> searchUsers(
            @Param("keyword") String keyword,
            @Param("status") UserStatus status,
            @Param("lastId") Long lastId,
            Pageable pageable
    );
}
