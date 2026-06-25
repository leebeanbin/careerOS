package com.careeros.domain.user.repository;

import com.careeros.domain.user.entity.User;
import com.careeros.domain.user.entity.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepository {

    private final JpaUserRepository jpaUserRepository;

    @Override
    public Optional<User> findById(Long id) {
        return jpaUserRepository.findById(id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return jpaUserRepository.findByEmail(email);
    }

    @Override
    public boolean existsByEmail(String email) {
        return jpaUserRepository.existsByEmail(email);
    }

    @Override
    public boolean existsByEmailAndStatusNot(String email, UserStatus status) {
        return jpaUserRepository.existsByEmailAndStatusNot(email, status);
    }

    @Override
    public User save(User user) {
        return jpaUserRepository.save(user);
    }

    @Override
    public java.util.List<User> searchUsers(com.careeros.domain.user.dto.UserSearchQuery query, Long lastId, int limit) {
        String keyword = query.keyword();
        String keywordParam = (keyword != null && !keyword.isBlank()) ? "%" + keyword.trim() + "%" : null;
        org.springframework.data.domain.PageRequest pageRequest = org.springframework.data.domain.PageRequest.of(0, limit);
        return jpaUserRepository.searchUsers(keywordParam, query.status(), lastId, pageRequest);
    }
}
