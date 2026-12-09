package org.budget.authservice.service;

import org.budget.authservice.dto.UserDto;
import org.budget.authservice.dto.UserUpdateRequest;

import java.util.UUID;

public interface UserService {

    void updateUser(UserUpdateRequest userUpdateRequest);

    UserDto getUser(UUID id);

    void deleteUser(UUID id);
}
