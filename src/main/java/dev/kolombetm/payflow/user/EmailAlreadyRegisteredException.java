package dev.kolombetm.payflow.user;

import dev.kolombetm.payflow.common.ConflictException;

public class EmailAlreadyRegisteredException extends ConflictException {
    public EmailAlreadyRegisteredException(String email) {
        super("Email: " + email + " is already registered");
    }
}
