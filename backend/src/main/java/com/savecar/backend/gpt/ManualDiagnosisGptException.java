package com.savecar.backend.gpt;

import org.springframework.http.HttpStatus;

public class ManualDiagnosisGptException extends RuntimeException {

    private final String code;
    private final boolean retryable;
    private final HttpStatus httpStatus;

    public ManualDiagnosisGptException(
            String code,
            String message,
            boolean retryable,
            HttpStatus httpStatus,
            Throwable cause
    ) {
        super(message, cause);
        this.code = code;
        this.retryable = retryable;
        this.httpStatus = httpStatus;
    }

    public String code() {
        return code;
    }

    public boolean retryable() {
        return retryable;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}
