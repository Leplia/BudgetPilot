package org.budget.authservice.exception;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("User is not exist");
    }
}
