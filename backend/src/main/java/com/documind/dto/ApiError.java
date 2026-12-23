package com.documind.dto;

import java.time.Instant;
import java.util.List;

/** The one error format used by every endpoint. */
public record ApiError(Instant timestamp, int status, String code, String message, List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
