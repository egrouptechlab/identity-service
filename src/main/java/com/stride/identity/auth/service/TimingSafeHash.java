package com.stride.identity.auth.service;

import lombok.experimental.UtilityClass;

/**
 * A BCrypt hash that matches no real password or secret. Checking a credential against it when
 * the account or client doesn't exist makes a miss take as long as a wrong password, so response
 * time doesn't reveal which usernames or client keys exist.
 */
@UtilityClass
class TimingSafeHash {
    static final String NO_MATCH = "$2a$10$PdvS5nUvShXa3sMNgFnBJOASHJOS49JQWbl0h2bJhQ52CUenj.kCG";
}
