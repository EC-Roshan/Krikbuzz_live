package com.krikbuzz.live.exception;

import org.springframework.http.HttpStatus;

public class ModerationBlockedException extends ApiException {

    public ModerationBlockedException(String message) {
        super(HttpStatus.valueOf(422), "MODERATION_BLOCKED", message);
    }
}
