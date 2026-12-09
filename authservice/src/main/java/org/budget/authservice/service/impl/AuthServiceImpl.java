package org.budget.authservice.service.impl;

import org.budget.commonaudit.events.BudgetEvents;
import org.springframework.context.ApplicationEventPublisher;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.AuthRequest;
import org.budget.authservice.dto.CredentialUpdateRequest;
import org.budget.authservice.dto.JwtResponse;
import org.budget.authservice.dto.RegisterRequest;
import org.budget.authservice.dto.account.AccountDtos.UserResponse;
import org.budget.authservice.exception.EmailAlreadyExistException;
import org.budget.authservice.exception.ErrorCreatingRefreshTokenException;
import org.budget.authservice.exception.LoginAlreadyExistException;
import org.budget.authservice.exception.WrongCredentialsException;
import org.budget.authservice.model.Credential;
import org.budget.authservice.model.User;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.repository.UserRepository;
import org.budget.authservice.service.AuthService;
import org.budget.authservice.service.EmailVerificationSender;
import org.budget.authservice.session.SessionStore;
import org.budget.authservice.session.UserSession;
import org.budget.authservice.util.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {
    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailVerificationSender emailVerificationSender;
    private final SessionStore sessions;
    private final ApplicationEventPublisher events;

    @Override
    public JwtResponse register(RegisterRequest request) {
        String login = request.getLogin() == null || request.getLogin().isBlank() ? null : request.getLogin().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (login != null && authRepository.existsByLogin(login)) {
            throw new LoginAlreadyExistException();
        }
        if (authRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistException();
        }
        Credential credential = authRepository.save(Credential.builder()
                .login(login)
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .build());
        User user = userRepository.save(User.builder()
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .country(request.getCountry().toUpperCase(Locale.ROOT))
                .photoUrl(request.getPhotoUrl())
                .credential(credential)
                .build());
        credential.setUser(user);
        authRepository.save(credential);

        // После коммита groupservice создаст пользователю личный счёт в его базовой валюте
        events.publishEvent(new BudgetEvents.UserRegistered(credential.getId(), user.getBaseCurrency()));
        // Письмо со ссылкой подтверждения email (пока ссылка пишется в лог)
        emailVerificationSender.send(credential.getId(), null, credential.getEmail());
        // В токенах и во всех сервисах пользователь — это id записи credentials
        return issueTokens(credential, request.rememberMeOrDefault());
    }

    @Override
    public JwtResponse login(AuthRequest request) {
        String identifier = request.identifier();
        if (identifier == null || request.getPassword() == null) {
            throw new WrongCredentialsException();
        }
        Credential credential = authRepository.findByLoginOrEmail(identifier, identifier);
        if (credential == null) {
            credential = authRepository.findByEmailIgnoreCase(identifier).orElse(null);
        }
        if (credential == null || !passwordEncoder.matches(request.getPassword(), credential.getPassword())) {
            throw new WrongCredentialsException();
        }
        return issueTokens(credential, request.rememberMeOrDefault());
    }

    @Override
    public JwtResponse refreshToken(String refreshToken) {
        Claims claims;
        try {
            claims = jwtTokenProvider.verify(refreshToken).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new ErrorCreatingRefreshTokenException();
        }
        if (!jwtTokenProvider.isRefreshToken(claims)) {
            throw new ErrorCreatingRefreshTokenException();
        }
        UUID credentialId = jwtTokenProvider.extractUserId(claims);
        // Сессия должна быть жива, а токен — последним выданным в ней (ротация: старый refresh не работает)
        UserSession session = sessions.find(jwtTokenProvider.extractSessionId(claims))
                .filter(s -> s.userId().equals(credentialId))
                .filter(s -> sha256(refreshToken).equals(s.refreshHash()))
                .orElseThrow(ErrorCreatingRefreshTokenException::new);
        Credential credential = authRepository.findById(credentialId)
                .orElseThrow(ErrorCreatingRefreshTokenException::new);
        sessions.touch(session.id());
        return tokensFor(credential, session.id(), true);
    }

    @Override
    public void updateCredential(CredentialUpdateRequest credentialUpdateRequest) {
        Credential credential = authRepository.findByLogin(credentialUpdateRequest.getLogin())
                .orElseThrow(WrongCredentialsException::new);
        credential.setEmail(credentialUpdateRequest.getEmail());
        credential.setPassword(passwordEncoder.encode(credentialUpdateRequest.getNewPass()));
        authRepository.save(credential);
    }

    /** Новая сессия в Redis и токены для неё. Refresh-токен выдаётся, если сессию нужно запомнить. */
    private JwtResponse issueTokens(Credential credential, boolean rememberMe) {
        UserSession session = sessions.create(credential.getId(), credential.getRole().name());
        return tokensFor(credential, session.id(), rememberMe);
    }

    private JwtResponse tokensFor(Credential credential, String sessionId, boolean withRefresh) {
        String role = credential.getRole().name();
        String access = jwtTokenProvider.generateAccessToken(credential.getId(), credential.getLogin(), sessionId, role);
        String refresh = null;
        if (withRefresh) {
            refresh = jwtTokenProvider.generateRefreshToken(credential.getId(), sessionId);
            sessions.setRefreshHash(sessionId, sha256(refresh));
        }
        return new JwtResponse(access, refresh, jwtTokenProvider.getAccessTtlSeconds(), UserResponse.of(credential));
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
