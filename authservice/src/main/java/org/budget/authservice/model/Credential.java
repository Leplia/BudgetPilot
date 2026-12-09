package org.budget.authservice.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name="credentials")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class Credential {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String login;
    private String email;
    private String password;

    @OneToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id", unique = true)
    private User user;

    /** Роль в системе; роли в группах (лидер, родитель, ребёнок) хранит groupservice. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private AccountRole role = AccountRole.USER;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;
}
