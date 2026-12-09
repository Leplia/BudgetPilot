package org.budget.authservice.service.impl;

import org.budget.authservice.dto.UserDto;
import org.budget.authservice.dto.UserUpdateRequest;
import org.budget.authservice.exception.UserNotFoundException;
import org.budget.authservice.exception.WrongCredentialsException;
import org.budget.authservice.mapper.UserMapper;
import org.budget.authservice.model.Credential;
import org.budget.authservice.model.User;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private AuthRepository authRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserServiceImpl userService;

    private User existingUser() {
        return User.builder()
                .id(USER_ID)
                .firstName("Old")
                .lastName("Name")
                .country("NL")
                .photoUrl("http://old-photo")
                .build();
    }

    // ---------- updateUser ----------

    @Test
    @DisplayName("updateUser: перезаписывает поля профиля и сохраняет пользователя")
    void updateUser_success() {
        User user = existingUser();
        Credential credential = Credential.builder().login("john").user(user).build();
        given(authRepository.findByLogin("john")).willReturn(Optional.of(credential));

        userService.updateUser(new UserUpdateRequest("john", "Max", "Payne", "DE", "http://new-photo"));

        assertThat(user.getFirstName()).isEqualTo("Max");
        assertThat(user.getLastName()).isEqualTo("Payne");
        assertThat(user.getCountry()).isEqualTo("DE");
        assertThat(user.getPhotoUrl()).isEqualTo("http://new-photo");
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("updateUser: неизвестный login -> WrongCredentialsException, ничего не сохраняется")
    void updateUser_unknownLogin_throws() {
        given(authRepository.findByLogin("ghost")).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateUser(
                new UserUpdateRequest("ghost", "Max", "Payne", "DE", null)))
                .isInstanceOf(WrongCredentialsException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    // ---------- getUser ----------

    @Test
    @DisplayName("getUser: возвращает DTO, полученный от маппера")
    void getUser_success() {
        User user = existingUser();
        UserDto dto = UserDto.builder()
                .firstName("Old").lastName("Name").country("NL").photoUrl("http://old-photo")
                .build();
        given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));
        given(userMapper.toDto(user)).willReturn(dto);

        UserDto result = userService.getUser(USER_ID);

        assertThat(result).isSameAs(dto);
    }

    @Test
    @DisplayName("getUser: пользователь не найден -> UserNotFoundException")
    void getUser_notFound_throws() {
        given(userRepository.findById(USER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUser(USER_ID))
                .isInstanceOf(UserNotFoundException.class);

        verifyNoInteractions(userMapper);
    }

    // ---------- deleteUser ----------

    @Test
    @DisplayName("deleteUser: существующий пользователь удаляется по id")
    void deleteUser_success() {
        given(userRepository.existsById(USER_ID)).willReturn(true);

        userService.deleteUser(USER_ID);

        verify(userRepository).deleteById(USER_ID);
    }

    @Test
    @DisplayName("deleteUser: пользователя нет -> UserNotFoundException, удаление не вызывается")
    void deleteUser_notFound_throws() {
        given(userRepository.existsById(USER_ID)).willReturn(false);

        assertThatThrownBy(() -> userService.deleteUser(USER_ID))
                .isInstanceOf(UserNotFoundException.class);

        verify(userRepository, never()).deleteById(any(UUID.class));
    }
}
