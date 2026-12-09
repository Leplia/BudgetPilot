package org.budget.authservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.budget.authservice.client.GroupMembershipClient;
import org.budget.authservice.dto.account.AccountDtos.*;
import org.budget.authservice.exception.ApiException;
import org.budget.authservice.model.AccountToken;
import org.budget.authservice.model.AccountTokenType;
import org.budget.authservice.model.Credential;
import org.budget.authservice.model.User;
import org.budget.authservice.notification.AccountNotifier;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.repository.UserRepository;
import org.budget.authservice.service.AccountService;
import org.budget.authservice.service.AccountTokenService;
import org.budget.authservice.service.EmailVerificationSender;
import org.budget.authservice.session.SessionStore;
import org.budget.commonaudit.events.BudgetEvents;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AccountServiceImpl implements AccountService {
    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountTokenService tokenService;
    private final EmailVerificationSender emailVerificationSender;
    private final AccountNotifier notifier;
    private final GroupMembershipClient groupMembershipClient;
    private final ApplicationEventPublisher events;
    private final SessionStore sessions;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    // ---------------------------------------------------------- сессии и ссылки

    @Override
    public void logout(UUID credentialId, String sessionId) {
        // Сессия удаляется из Redis: access- и refresh-токены этой сессии сразу перестают действовать
        if (sessionId != null && !sessionId.isBlank()) {
            sessions.find(sessionId)
                    .filter(s -> s.userId().equals(credentialId))
                    .ifPresent(s -> sessions.delete(sessionId));
        } else {
            sessions.deleteAllForUser(credentialId, null);
        }
    }

    @Override
    public void forgotPassword(String email) {
        authRepository.findByEmailIgnoreCase(email.trim()).ifPresent(c -> {
            String token = tokenService.issue(c.getId(), AccountTokenType.RESET_PASSWORD, null);
            notifier.sendPasswordReset(c.getEmail(), frontendUrl + "/reset-password?token=" + token);
        });
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        AccountToken token = tokenService.consume(request.token(), AccountTokenType.RESET_PASSWORD);
        Credential c = findCredential(token.getCredentialId());
        c.setPassword(passwordEncoder.encode(request.newPassword()));
        sessions.deleteAllForUser(c.getId(), null); // после сброса пароля входить нужно заново везде
    }

    @Override
    public void verifyEmail(String rawToken) {
        AccountToken token = tokenService.consume(rawToken, AccountTokenType.VERIFY_EMAIL);
        Credential c = findCredential(token.getCredentialId());
        if (token.getNewEmail() != null) {
            // Смена email: адрес мог занять кто-то другой, пока письмо шло
            if (!token.getNewEmail().equalsIgnoreCase(c.getEmail())
                    && authRepository.existsByEmailIgnoreCase(token.getNewEmail())) {
                throw ApiException.conflict("EMAIL_TAKEN", "Этот email уже занят");
            }
            c.setEmail(token.getNewEmail());
        }
        c.setEmailVerified(true);
    }

    // ------------------------------------------------------------- профиль

    @Override
    @Transactional(readOnly = true)
    public UserResponse me(UUID credentialId) {
        return UserResponse.of(findCredential(credentialId));
    }

    @Override
    public UserResponse updateMe(UUID credentialId, UpdateProfileRequest request) {
        Credential c = findCredential(credentialId);
        User u = requireUser(c);
        if (request.firstName() != null) u.setFirstName(request.firstName().trim());
        if (request.lastName() != null) u.setLastName(request.lastName().trim());
        if (request.country() != null) u.setCountry(request.country());
        if (request.baseCurrency() != null) u.setBaseCurrency(request.baseCurrency());
        if (request.avatarColor() != null) u.setAvatarColor(request.avatarColor());
        userRepository.save(u);
        // groupservice сбросит закешированную карточку пользователя
        events.publishEvent(new BudgetEvents.UserUpdated(credentialId));
        return UserResponse.of(c);
    }

    @Override
    public void changeEmail(UUID credentialId, ChangeEmailRequest request) {
        Credential c = findCredential(credentialId);
        checkPassword(c, request.password());
        String newEmail = request.newEmail().trim();
        if (newEmail.equalsIgnoreCase(c.getEmail())) {
            throw ApiException.badRequest("SAME_EMAIL", "Это ваш текущий email");
        }
        if (authRepository.existsByEmailIgnoreCase(newEmail)) {
            throw ApiException.conflict("EMAIL_TAKEN", "Этот email уже занят");
        }
        // Email меняется только после перехода по ссылке из письма на новый адрес
        emailVerificationSender.send(c.getId(), newEmail, newEmail);
    }

    @Override
    public void changePassword(UUID credentialId, String currentSessionId, ChangePasswordRequest request) {
        Credential c = findCredential(credentialId);
        checkPassword(c, request.currentPassword());
        if (passwordEncoder.matches(request.newPassword(), c.getPassword())) {
            throw ApiException.badRequest("SAME_PASSWORD", "Новый пароль должен отличаться от текущего");
        }
        c.setPassword(passwordEncoder.encode(request.newPassword()));
        sessions.deleteAllForUser(c.getId(), currentSessionId); // остальные устройства выйдут
    }

    @Override
    public void deleteMe(UUID credentialId) {
        Credential c = findCredential(credentialId);
        if (groupMembershipClient.isLeaderAnywhere(credentialId)) {
            throw ApiException.conflict("LEADER_CANNOT_DELETE",
                    "Вы лидер группы: передайте роль лидера или удалите группу, затем удалите аккаунт");
        }
        // После коммита groupservice уберёт пользователя из групп
        events.publishEvent(new BudgetEvents.UserDeleted(credentialId));
        sessions.deleteAllForUser(credentialId, null);
        if (c.getUser() != null) {
            userRepository.delete(c.getUser()); // учётные данные удаляются каскадом
        } else {
            authRepository.delete(c);
        }
    }

    // ------------------------------------------------------------ внутренние

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> findByIds(List<UUID> credentialIds) {
        if (credentialIds == null || credentialIds.isEmpty()) {
            return List.of();
        }
        return authRepository.findAllById(credentialIds).stream().map(UserResponse::of).toList();
    }


    // ------------------------------------------------------------- helpers

    private Credential findCredential(UUID credentialId) {
        return authRepository.findById(credentialId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Пользователь не найден"));
    }

    private User requireUser(Credential c) {
        if (c.getUser() == null) {
            throw ApiException.notFound("USER_NOT_FOUND", "Профиль пользователя не найден");
        }
        return c.getUser();
    }

    private void checkPassword(Credential c, String password) {
        if (password == null || !passwordEncoder.matches(password, c.getPassword())) {
            // 400, а не 401: 401 фронт трактует как истёкший токен
            throw ApiException.badRequest("WRONG_PASSWORD", "Неверный пароль");
        }
    }
}
