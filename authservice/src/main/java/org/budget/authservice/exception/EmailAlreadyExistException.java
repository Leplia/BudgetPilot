package org.budget.authservice.exception;

public class EmailAlreadyExistException extends RuntimeException {
    public EmailAlreadyExistException() {
        super("Пользователь с таким email уже существует");
    }
}
