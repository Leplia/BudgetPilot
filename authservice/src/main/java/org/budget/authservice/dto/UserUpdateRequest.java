package org.budget.authservice.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserUpdateRequest {
    private String login;

    private String firstName;
    private String lastName;
    private String country;
    private String photoUrl;
}
