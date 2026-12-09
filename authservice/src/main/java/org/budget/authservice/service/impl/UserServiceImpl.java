package org.budget.authservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.UserDto;
import org.budget.authservice.dto.UserUpdateRequest;
import org.budget.authservice.exception.UserNotFoundException;
import org.budget.authservice.exception.WrongCredentialsException;
import org.budget.authservice.mapper.UserMapper;
import org.budget.authservice.model.Credential;
import org.budget.authservice.model.User;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.repository.UserRepository;
import org.budget.authservice.service.UserService;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final AuthRepository authRepository;
    @Override
    public void updateUser(UserUpdateRequest userUpdateRequest) {
        User user= authRepository.findByLogin(userUpdateRequest.getLogin()).orElseThrow(WrongCredentialsException::new).getUser();
        user.setFirstName(userUpdateRequest.getFirstName());
        user.setLastName(userUpdateRequest.getLastName());
        user.setCountry(userUpdateRequest.getCountry());
        user.setPhotoUrl(userUpdateRequest.getPhotoUrl());
        userRepository.save(user);
    }

    @Override
    public UserDto getUser(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(UserNotFoundException::new);
        return userMapper.toDto(user);
    }

    @Override
    public void deleteUser(UUID id) {
        if (!userRepository.existsById(id)) {
            throw new UserNotFoundException();
        }
        userRepository.deleteById(id);
    }
}
