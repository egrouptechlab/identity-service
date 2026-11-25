package com.stride.identity.merchant.model;

/** Audit actor associated with a document or check. */
public record SubjectActor(String action, Long subjectId, String name) {}
