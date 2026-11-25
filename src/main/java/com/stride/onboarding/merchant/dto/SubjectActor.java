package com.stride.onboarding.merchant.dto;

/** Audit actor associated with a document or check. */
public record SubjectActor(String action, Long subjectId, String name) {}
