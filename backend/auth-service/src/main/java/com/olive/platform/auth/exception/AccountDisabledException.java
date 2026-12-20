package com.olive.platform.auth.exception;

public class AccountDisabledException extends RuntimeException {
    public AccountDisabledException() {
        super("User account is disabled");
    }
}
