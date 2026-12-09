package org.budget.authservice.dto;

import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class CredentialUpdateRequest {
    private String login;

    private String email;
    private String newPass;
}
