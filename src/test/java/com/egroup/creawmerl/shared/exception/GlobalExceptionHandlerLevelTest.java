package com.egroup.creawmerl.shared.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.event.Level;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerLevelTest {

    @Test
    @DisplayName("a refused action is a warning, but a wrong password or code at sign-in is not")
    void forbidden() {
        ForbiddenException refused = new ForbiddenException("You don't have access to this.");

        assertThat(GlobalExceptionHandler.levelFor(refused, "/referrals/{referralId}/accept")).isEqualTo(Level.WARN);
        assertThat(GlobalExceptionHandler.levelFor(refused, "/auth/login")).isEqualTo(Level.INFO);
        assertThat(GlobalExceptionHandler.levelFor(refused, "/auth/otp/verify")).isEqualTo(Level.INFO);
    }

    @Test
    @DisplayName("lockouts and rate limits are warnings")
    void lockedAndRateLimited() {
        assertThat(GlobalExceptionHandler.levelFor(new LockedException("Locked."), "/auth/login")).isEqualTo(Level.WARN);
        assertThat(GlobalExceptionHandler.levelFor(new RateLimitedException("Wait.", 30), "/auth/otp/resend")).isEqualTo(Level.WARN);
    }

    @Test
    @DisplayName("a clientId replayed for another record is a warning; other duplicates are not")
    void duplicates() {
        assertThat(GlobalExceptionHandler.levelFor(ValidationException.duplicate("clientId", "Used for another record."), "/participants"))
                .isEqualTo(Level.WARN);
        assertThat(GlobalExceptionHandler.levelFor(ValidationException.duplicate("name", "Lookup name already exists."), "/donors"))
                .isEqualTo(Level.INFO);
    }

    @Test
    @DisplayName("an ended session, a missing record and a validation error stay informational")
    void routineErrors() {
        assertThat(GlobalExceptionHandler.levelFor(new UnauthorizedException("Session ended."), "/participants")).isEqualTo(Level.INFO);
        assertThat(GlobalExceptionHandler.levelFor(new NotFoundException("Not found."), "/participants/{participantId}")).isEqualTo(Level.INFO);
        assertThat(GlobalExceptionHandler.levelFor(ValidationException.field("name", "Required."), "/donors")).isEqualTo(Level.INFO);
    }
}
