package com.careeros.domain.user.service;

import com.careeros.domain.user.dto.UserDto;

public interface UserService {
    UserDto.ProfileResponse getMe(Long userId);
    UserDto.UpdateResponse updateMe(Long userId, UserDto.UpdateRequest request);
    void deleteMe(Long userId);
}
