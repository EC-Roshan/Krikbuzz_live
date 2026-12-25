package com.krikbuzz.live.exception;

import org.springframework.http.HttpStatus;

public class DuplicateEmailException extends ApiException {

    public DuplicateEmailException(String email) {
        super(HttpStatus.CONFLICT, "EMAIL_EXISTS", "An account with this email already exists");
    }
}
