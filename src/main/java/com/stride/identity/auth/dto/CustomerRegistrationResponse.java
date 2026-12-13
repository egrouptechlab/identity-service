package com.stride.identity.auth.dto;

/** Response acknowledging a customer registration. */
public record CustomerRegistrationResponse(long accountId, String status) {}
