package org.budget.authservice.repository;

import org.budget.authservice.model.Credential;
import org.springframework.data.jpa.repository.JpaRepository;

import javax.swing.text.html.Option;
import java.util.Optional;
import java.util.UUID;

public interface AuthRepository extends JpaRepository<Credential, UUID> {

    Credential findByLoginOrEmail(String identifier, String identifier1);

    Optional<Credential> findByLogin(String login);

    Optional<Credential> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByLogin(String login);
}
