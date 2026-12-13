package com.stride.identity.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Email address submitted to request another verification message; the endpoint does not reveal account existence. */
public record CustomerEmailRequest(@NotBlank @Email @Size(max = 160) String email) {}
