package com.careeros.domain.user.repository;

import com.careeros.domain.user.dto.UserSearchQuery;
import com.careeros.domain.user.entity.User;
import com.careeros.domain.user.entity.UserStatus;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    Optional<User> findById(Long id);
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByEmailAndStatusNot(String email, UserStatus status);
    User save(User user);
    List<User> searchUsers(UserSearchQuery query, Long lastId, int limit);

    default User getByIdOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new DomainException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
