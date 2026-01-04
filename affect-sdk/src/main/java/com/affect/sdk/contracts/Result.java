package com.affect.sdk.contracts;

public class Result<T, E> {
    private final T value;
    private final E error;
    private final boolean isSuccess;

    private Result(T value, E error, boolean isSuccess) {
        this.value = value;
        this.error = error;
        this.isSuccess = isSuccess;
    }

    public static <T, E> Result<T, E> success(T value) {
        return new Result<>(value, null, true);
    }

    public static <T, E> Result<T, E> error(E error) {
        return new Result<>(null, error, false);
    }

    public boolean isSuccess() {
        return isSuccess;
    }

    public boolean isError() {
        return !isSuccess;
    }

    public T getValue() {
        if (!isSuccess) {
            throw new IllegalStateException("Cannot get value from error result");
        }
        return value;
    }

    public E getError() {
        if (isSuccess) {
            throw new IllegalStateException("Cannot get error from success result");
        }
        return error;
    }

    @Override
    public String toString() {
        if (isSuccess) {
            return "Result{success, value=" + value + '}';
        } else {
            return "Result{error, error=" + error + '}';
        }
    }
}