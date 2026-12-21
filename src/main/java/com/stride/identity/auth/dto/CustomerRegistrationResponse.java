package com.stride.identity.auth.dto;

import lombok.Value;

/** Response acknowledging a customer registration. */
@Value
public class CustomerRegistrationResponse {
    long accountId;
    String status;
}
