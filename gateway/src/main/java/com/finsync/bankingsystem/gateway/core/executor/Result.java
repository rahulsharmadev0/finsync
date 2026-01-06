package com.finsync.bankingsystem.gateway.core.executor;

import java.util.Optional;
import java.util.function.Function;

public final class Result<T> {

    private final T value;
    private final Exception error;

    private Result(T value, Exception error) {
        this.value = value;
        this.error = error;
    }

    /* ---------- Factory Methods ---------- */

    public static <T> Result<T> success(T value) {
        return new Result<>(value, null);
    }

    public static <T> Result<T> failure(Exception error) {
        return new Result<>(null, error);
    }

    /* ---------- State ---------- */

    public boolean isSuccess() {
        return error == null;
    }

    public boolean isFailure() {
        return error != null;
    }

    /* ---------- Accessors ---------- */

    public T getValue() {
        if (isFailure()) {
            throw new IllegalStateException(
                    "Cannot get value from failed Result", error);
        }
        return value;
    }

    public Optional<Exception> getError() {
        return Optional.ofNullable(error);
    }

    /* ---------- Composition ---------- */

    public <U> Result<U> map(Function<T, U> mapper) {
        if (isFailure()) {
            return Result.failure(error);
        }
        try {
            return Result.success(mapper.apply(value));
        } catch (Exception e) {
            return Result.failure(e);
        }
    }

    public <U> Result<U> flatMap(Function<T, Result<U>> mapper) {
        if (isFailure()) {
            return Result.failure(error);
        }
        try {
            return mapper.apply(value);
        } catch (Exception e) {
            return Result.failure(e);
        }
    }

    /* ---------- Boundary ---------- */

    public T orElseThrow(Function<Exception, RuntimeException> exceptionMapper) {
        if (isSuccess()) {
            return value;
        }
        throw exceptionMapper.apply(error);
    }
}
