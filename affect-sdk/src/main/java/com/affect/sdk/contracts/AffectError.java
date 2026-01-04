package com.affect.sdk.contracts;

public class AffectError {
    private final int code;
    private final String message;
    private final Throwable cause;

    public AffectError(int code, String message, Throwable cause) {
        this.code = code;
        this.message = message;
        this.cause = cause;
    }

    public AffectError(int code, String message) {
        this(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public Throwable getCause() {
        return cause;
    }

    @Override
    public String toString() {
        return "AffectError{" +
                "code=" + code +
                ", message='" + message + '\'' +
                ", cause=" + cause +
                '}';
    }
}