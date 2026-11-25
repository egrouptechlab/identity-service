package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.CallerMatch;
import com.egroup.creawmerl.platform.participants.dto.CallerMatchDto;
import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CallerIdentificationService: who is calling the channels, by phone or by ID number")
class CallerIdentificationServiceTest {

    /** 01:00 on 8 Nov in Nairobi, still 7 Nov in UTC: age is counted on the Nairobi date. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-07T22:00:00Z"), ZoneOffset.UTC);
    private static final int MINIMUM_AGE = 18;
    private static final String CALLING_PHONE = "+254 712 345 678";

    @Mock
    private ParticipantRepository participantRepository;
    @Mock
    private LocationService locationService;

    private CallerIdentificationService service;

    @BeforeEach
    void setUp() {
        service = new CallerIdentificationService(participantRepository, locationService, CLOCK);
    }

    private static Participant participant(final int id, final Consumer<Participant> change) {
        Participant participant = new Participant();
        participant.setId(id);
        participant.setPhoneNumber("0712345678");
        participant.setDateOfBirth(LocalDate.of(1990, 3, 1));
        change.accept(participant);
        return participant;
    }

    private static Participant adult(final int id) {
        return participant(id, p -> { });
    }

    private void onPhone(final Participant... participants) {
        when(participantRepository.findByPhoneNumberEndingWithAndDeletedFalse("5678")).thenReturn(List.of(participants));
    }

    @Nested
    @DisplayName("by phone")
    class ByPhone {

        @Test
        @DisplayName("a phone on exactly one adult's record identifies them, whatever the number's format")
        void one() {
            onPhone(adult(7));

            assertThat(service.byPhone(CALLING_PHONE, MINIMUM_AGE)).isEqualTo(new CallerMatchDto(CallerMatch.ONE, 7, true));
        }

        @Test
        @DisplayName("a phone on several records is SEVERAL, a minor's record among them included, so no one is picked")
        void several() {
            onPhone(adult(7), participant(8, p -> p.setDateOfBirth(LocalDate.of(2012, 1, 1))));

            assertThat(service.byPhone(CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.SEVERAL);
        }

        @Test
        @DisplayName("a phone on no record, on a minor's only, or on an inactive record only, is NONE")
        void none() {
            onPhone();
            assertThat(service.byPhone(CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);

            onPhone(participant(8, p -> p.setDateOfBirth(LocalDate.of(2012, 1, 1))));
            assertThat(service.byPhone(CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);

            onPhone(participant(9, p -> p.setStatus(RecordStatus.INACTIVE.name())));
            assertThat(service.byPhone(CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);
        }

        @Test
        @DisplayName("a stored number that only ends the same way isn't a match")
        void differentNumber() {
            onPhone(participant(7, p -> p.setPhoneNumber("0799345678")));

            assertThat(service.byPhone(CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);
        }
    }

    @Nested
    @DisplayName("minimum age")
    class MinimumAge {

        private CallerMatch matchFor(final Consumer<Participant> change) {
            onPhone(participant(7, change));
            return service.byPhone(CALLING_PHONE, MINIMUM_AGE).match();
        }

        @Test
        @DisplayName("18 on today's Nairobi date counts, even when it is still the day before in UTC")
        void birthdayInNairobi() {
            assertThat(matchFor(p -> p.setDateOfBirth(LocalDate.of(2008, 11, 8)))).isEqualTo(CallerMatch.ONE);
            assertThat(matchFor(p -> p.setDateOfBirth(LocalDate.of(2008, 11, 9)))).isEqualTo(CallerMatch.NONE);
        }

        @Test
        @DisplayName("with no date of birth, only a bracket wholly at or over the age counts; none at all doesn't")
        void bracket() {
            assertThat(matchFor(p -> { p.setDateOfBirth(null); p.setAgeBracket(AgeBracket.AGE_20_24); })).isEqualTo(CallerMatch.ONE);
            assertThat(matchFor(p -> { p.setDateOfBirth(null); p.setAgeBracket(AgeBracket.AGE_15_19); })).isEqualTo(CallerMatch.NONE);
            assertThat(matchFor(p -> { p.setDateOfBirth(null); p.setAgeBracket(null); })).isEqualTo(CallerMatch.NONE);
        }
    }

    @Nested
    @DisplayName("by ID number")
    class ByIdNumber {

        @Test
        @DisplayName("an ID number typed with spaces or in lower case matches the one adult who has it")
        void normalised() {
            when(participantRepository.findByNormalisedIdNumber("A1234567")).thenReturn(List.of(adult(7)));

            assertThat(service.byIdNumber(" a123 4567 ", "0722000111", MINIMUM_AGE)).isEqualTo(new CallerMatchDto(CallerMatch.ONE, 7, false));
        }

        @Test
        @DisplayName("on the participant's own phone the match says so")
        void ownPhone() {
            when(participantRepository.findByNormalisedIdNumber("12345678")).thenReturn(List.of(adult(7)));

            assertThat(service.byIdNumber("12345678", CALLING_PHONE, MINIMUM_AGE).ownPhone()).isTrue();
        }

        @Test
        @DisplayName("a CREAW number is matched on the CREAW id instead")
        void creawNumber() {
            when(participantRepository.findByCreawIdIgnoreCaseAndDeletedFalse("C-11011407")).thenReturn(List.of(adult(7)));

            assertThat(service.byIdNumber("c-11011407", CALLING_PHONE, MINIMUM_AGE).participantId()).isEqualTo(7);
        }

        @Test
        @DisplayName("an unknown ID, an ID on two records, or a minor's ID is NONE")
        void none() {
            when(participantRepository.findByNormalisedIdNumber("11111111")).thenReturn(List.of());
            when(participantRepository.findByNormalisedIdNumber("22222222")).thenReturn(List.of(adult(7), adult(8)));
            when(participantRepository.findByNormalisedIdNumber("33333333"))
                    .thenReturn(List.of(participant(9, p -> p.setDateOfBirth(LocalDate.of(2010, 5, 5)))));

            assertThat(service.byIdNumber("11111111", CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);
            assertThat(service.byIdNumber("22222222", CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);
            assertThat(service.byIdNumber("33333333", CALLING_PHONE, MINIMUM_AGE).match()).isEqualTo(CallerMatch.NONE);
        }
    }

    @Test
    @DisplayName("the participant's county comes from their ward")
    void county() {
        when(participantRepository.findById(7)).thenReturn(Optional.of(participant(7, p -> p.setWardId(31))));
        when(locationService.findWardPlaces(List.of(31))).thenReturn(Map.of(31, new WardPlaceDto(31, "Ward", 4, "County")));

        assertThat(service.findCountyId(7)).contains(4);
    }
}
