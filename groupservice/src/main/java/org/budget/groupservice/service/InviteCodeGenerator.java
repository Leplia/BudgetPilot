package org.budget.groupservice.service;

import lombok.RequiredArgsConstructor;
import org.budget.groupservice.repository.FamilyGroupRepository;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Генерирует уникальный код приглашения без похожих символов (0/O, 1/I). */
@Component
@RequiredArgsConstructor
public class InviteCodeGenerator {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyGroupRepository groupRepository;

    public String generateUnique() {
        String code;
        do {
            StringBuilder sb = new StringBuilder(LENGTH);
            for (int i = 0; i < LENGTH; i++) {
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            code = sb.toString();
        } while (groupRepository.existsByInviteCode(code));
        return code;
    }
}
