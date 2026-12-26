package com.rohan.wallet;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class ApiException extends ResponseStatusException {
    private ApiException(HttpStatus status, String reason) { super(status, reason); }

    static ApiException badRequest(String r) { return new ApiException(HttpStatus.BAD_REQUEST, r); }
    static ApiException unauthorized(String r) { return new ApiException(HttpStatus.UNAUTHORIZED, r); }
    static ApiException notFound(String r) { return new ApiException(HttpStatus.NOT_FOUND, r); }
    static ApiException conflict(String r) { return new ApiException(HttpStatus.CONFLICT, r); }
    static ApiException unprocessable(String r) { return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, r); }
}
