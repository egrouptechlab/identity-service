package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.ConsentDto;
import com.egroup.creawmerl.platform.participants.dto.CreateParticipantDto;
import com.egroup.creawmerl.platform.participants.dto.DuplicateMatchDto;
import com.egroup.creawmerl.platform.participants.dto.FieldParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.FieldRegistrationDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantPageResponseDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.dto.RegisterParticipantDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateParticipantDto;
import com.egroup.creawmerl.platform.participants.mapper.ParticipantMapper;
import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import com.egroup.creawmerl.platform.participants.model.IdType;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnroller;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnrolments;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Participant services: registration, corrections, the registry and field reads")
class ParticipantServicesTest {

    private static final int VAWG = 1;
    private static final int WEE = 2;
    private static final int WARD = 311;
    private static final int CALLER = 4;
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("6f1c0e8a-3b2d-4c55-9a7e-2d1f0b9c4e11");

    @Mock
    private ParticipantRepository participantRepository;
    @Mock
    private ParticipantEnrolments enrolments;
    @Mock
    private LocationService locationService;
    @Mock
    private PillarService pillarService;
    @Mock
    private DocumentCaptureService documentCaptureService;
    @Mock
    private ParticipantEnroller enroller;
    @Mock
    private PermissionEvaluator permissionEvaluator;

    private ParticipantQueryService queryService;
    private ParticipantFieldService fieldService;
    private ParticipantRegistrationService registrationService;
    private ParticipantUpdateService updateService;

    @BeforeEach
    void setUp() {
        ParticipantMapper mapper = new ParticipantMapper();
        ParticipantDetailsValidator validator = new ParticipantDetailsValidator(participantRepository, locationService, Clock.fixed(NOW, ZoneOffset.UTC));
        ParticipantAccess access = new ParticipantAccess(permissionEvaluator, enrolments);
        queryService = new ParticipantQueryService(participantRepository, access, enrolments, locationService, pillarService, mapper);
        fieldService = new ParticipantFieldService(participantRepository, access, enrolments, pillarService, mapper);
        registrationService = new ParticipantRegistrationService(participantRepository, validator, mapper, queryService, fieldService, documentCaptureService,
                enroller, access, Clock.fixed(NOW, ZoneOffset.UTC));
        updateService = new ParticipantUpdateService(participantRepository, validator, mapper, queryService, access);

        SignedInUser.signIn(CALLER);
        everywhere();
        when(enrolments.findLiveEnrolments(anyCollection())).thenReturn(Map.of());
        when(pillarService.findCodesById()).thenReturn(Map.of(VAWG, "VAWG", WEE, "WEE"));
        when(locationService.isWardActive(WARD)).thenReturn(true);
        when(locationService.findWardPlaces(anyCollection())).thenReturn(Map.of());
        when(participantRepository.saveAndFlush(any(Participant.class))).thenAnswer(call -> {
            Participant saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(7);
            return saved;
        });
    }

    /** The caller holds every participant code for all pillars. */
    private void everywhere() {
        when(permissionEvaluator.findPillarsWith(any())).thenReturn(PillarScope.ALL);
        when(permissionEvaluator.holds(any(), anyInt())).thenReturn(true);
    }

    /** The caller holds {@code code} for these pillars only. */
    private void onlyIn(final PermissionCode code, final Integer... pillarIds) {
        PillarScope scope = new PillarScope(false, Set.of(pillarIds));
        when(permissionEvaluator.findPillarsWith(code)).thenReturn(scope);
        when(permissionEvaluator.holds(eq(code), anyInt())).thenAnswer(call -> scope.includes(call.getArgument(1)));
    }

    private static Participant participant(final int id) {
        Participant participant = new Participant();
        participant.setId(id);
        participant.setCreawId("C-" + (11011400 + id));
        participant.setFirstName("Achieng");
        participant.setLastName("Otieno");
        participant.setPhoneNumber("0712345678");
        participant.setIdNumberType(IdType.NATIONAL_ID);
        participant.setIdNumber("30123456");
        participant.setRegisteredAt(NOW);
        return participant;
    }

    private void stored(final Participant participant) {
        when(participantRepository.findById(participant.getId())).thenReturn(Optional.of(participant));
    }

    private void enrolledIn(final int participantId, final Integer... pillarIds) {
        when(enrolments.findLiveEnrolments(anyCollection())).thenReturn(Map.of(participantId, java.util.Arrays.stream(pillarIds)
                .map(pillarId -> ParticipantEnrolmentDto.builder().id(10 + pillarId).pillarId(pillarId).status("OPEN").stageCode("RISK_ASSESSMENT")
                        .enrolledAt(NOW).lastActivityAt(NOW).build())
                .toList()));
    }

    private static FieldParticipantFiltersDto fieldSearch(final String search, final String notEnrolledIn) {
        FieldParticipantFiltersDto filters = new FieldParticipantFiltersDto();
        filters.setSearch(search);
        filters.setNotEnrolledIn(notEnrolledIn);
        return filters;
    }

    private static CreateParticipantDto portal(final IdType type, final String number, final LocalDate dateOfBirth, final AgeBracket bracket) {
        return CreateParticipantDto.builder().firstName(" Achieng ").lastName("Otieno").idNumberType(type).idNumber(number)
                .phoneNumber("0712345678").dateOfBirth(dateOfBirth).ageBracket(bracket).gender(Gender.FEMALE).wardId(WARD).consentGiven(true).build();
    }

    private static RegisterParticipantDto field(final boolean consent, final List<FieldDocumentRequestDto> documents) {
        return RegisterParticipantDto.builder().clientId(CLIENT_ID).firstName("Achieng").lastName("Otieno").gender(Gender.FEMALE)
                .ageBracket(AgeBracket.AGE_25_29).idType(IdType.NATIONAL_ID).idNumber("30123456").phone("0712345678").wardId(WARD)
                .consent(new ConsentDto(consent, NOW)).documents(documents).registeredAt(NOW).build();
    }

    @Nested
    @DisplayName("registration")
    class Registration {

        @Test
        @DisplayName("sets creaw_id from the new id in the same transaction, with one insert, and records who registered")
        void creawId() {
            ParticipantResponseDto created = registrationService.registerParticipant(portal(IdType.NATIONAL_ID, "30123456", null, AgeBracket.AGE_25_29));

            verify(participantRepository).assignCreawId(7, "C-11011407");
            assertThat(created.getCreawId()).isEqualTo("C-11011407");
            assertThat(created.getFirstName()).isEqualTo("Achieng");
            assertThat(created.getRegisteredBy()).isEqualTo(CALLER);
        }

        @Test
        @DisplayName("an ID number another participant has, ignoring case → 422 DUPLICATE, and nothing is saved")
        void duplicateIdNumber() {
            when(participantRepository.existsByIdNumberIgnoreCaseAndDeletedFalseAndIdNot("30123456", 0)).thenReturn(true);

            assertThatThrownBy(() -> registrationService.registerParticipant(portal(IdType.NATIONAL_ID, "30123456", null, null)))
                    .isInstanceOfSatisfying(ValidationException.class, e -> {
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                        assertThat(e.getErrors().getFirst().field()).isEqualTo("idNumber");
                    });
            verify(participantRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("NO_ID takes no number, every other type needs one, and the ward must be active")
        void identityRules() {
            assertThatThrownBy(() -> registrationService.registerParticipant(portal(IdType.NO_ID, "30123456", null, null)))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> registrationService.registerParticipant(portal(IdType.PASSPORT, " ", null, null)))
                    .isInstanceOf(ValidationException.class);
            when(locationService.isWardActive(WARD)).thenReturn(false);
            assertThatThrownBy(() -> registrationService.registerParticipant(portal(IdType.NO_ID, null, null, null)))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("wardId"));
            verify(participantRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("the age bracket follows the date of birth, and one that disagrees → 422")
        void ageBracket() {
            LocalDate born = LocalDate.of(1998, 4, 12);
            assertThat(registrationService.registerParticipant(portal(IdType.NO_ID, null, born, null)).getAgeBracket()).isEqualTo(AgeBracket.AGE_25_29);
            assertThatThrownBy(() -> registrationService.registerParticipant(portal(IdType.NO_ID, null, born, AgeBracket.AGE_40_49)))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("ageBracket"));
        }

        @Test
        @DisplayName("registering without an enrolment needs only the route's PARTICIPANT_WRITE")
        void registrationWithoutEnrolment() {
            onlyIn(PermissionCode.PARTICIPANT_WRITE, WEE);
            assertThat(registrationService.registerParticipant(portal(IdType.NO_ID, null, null, null)).getId()).isEqualTo(7);
            verify(participantRepository).saveAndFlush(any());
        }

        @Test
        @DisplayName("with enrolInPillarId, the new participant is enrolled in the requested active pillar")
        void registerAndEnrol() {
            CreateParticipantDto dto = CreateParticipantDto.builder().firstName("Achieng").lastName("Otieno").idNumberType(IdType.NO_ID)
                    .wardId(WARD).enrolInPillarId(WEE).build();

            registrationService.registerParticipant(dto);

            verify(enroller).enrolFromRegistration(7, WEE);
        }

        @Test
        @DisplayName("with enrolInPillarId, PARTICIPANT_WRITE is needed for that pillar (403), before anything is saved")
        void registerAndEnrolNeedsThePillar() {
            onlyIn(PermissionCode.PARTICIPANT_WRITE, WEE);
            CreateParticipantDto dto = CreateParticipantDto.builder().firstName("Achieng").lastName("Otieno").idNumberType(IdType.NO_ID)
                    .wardId(WARD).enrolInPillarId(VAWG).build();

            assertThatThrownBy(() -> registrationService.registerParticipant(dto)).isInstanceOf(ForbiddenException.class);
            verify(participantRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("from the app: the documents are attached to the participant under the REGISTRATION form, and the result is new")
        void fieldRegistration() {
            List<FieldDocumentRequestDto> documents = List.of(new FieldDocumentRequestDto("CONSENT_FORM", 1, false, "https://files.example/consent.pdf"));

            FieldRegistrationDto registration = registrationService.registerFromField(field(true, documents));

            assertThat(registration.created()).isTrue();
            assertThat(registration.participant().getClientId()).isEqualTo(CLIENT_ID.toString());
            verify(documentCaptureService).attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.PARTICIPANT, 7, 7), "REGISTRATION", null, documents);
        }

        @Test
        @DisplayName("a replayed clientId returns the first registration and changes nothing")
        void replay() {
            Participant first = participant(7);
            first.setSyncRef(CLIENT_ID.toString());
            when(participantRepository.findBySyncRef(CLIENT_ID.toString())).thenReturn(Optional.of(first));

            FieldRegistrationDto registration = registrationService.registerFromField(field(true, List.of()));

            assertThat(registration.created()).isFalse();
            assertThat(registration.participant().getId()).isEqualTo(7);
            verify(participantRepository, never()).saveAndFlush(any());
            verify(documentCaptureService, never()).attachFieldDocuments(any(), any(), any(), any());
        }

        @Test
        @DisplayName("from the app, no consent → 422")
        void noConsent() {
            assertThatThrownBy(() -> registrationService.registerFromField(field(false, List.of())))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("consent.captured"));
            verify(participantRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("corrections")
    class Corrections {

        private UpdateParticipantDto change(final String phone, final Gender gender, final String idNumber) {
            return UpdateParticipantDto.builder().phoneNumber(phone).gender(gender).idNumber(idNumber).build();
        }

        @Test
        @DisplayName("a participant not yet enrolled can be corrected by anyone with PARTICIPANT_UPDATE")
        void identityTier() {
            onlyIn(PermissionCode.PARTICIPANT_UPDATE, WEE);
            stored(participant(7));

            assertThat(updateService.updateParticipant(7, change(null, Gender.MALE, null)).getGender()).isEqualTo(Gender.MALE);
            verify(participantRepository).saveAndFlush(any());
            assertThat(updateService.updateParticipant(7, change("0799 000 111", null, null)).getMaskedPhoneNumber()).isEqualTo("0799***111");
        }

        @Test
        @DisplayName("an enrolled participant needs PARTICIPANT_UPDATE for one of their pillars: 404 when unseen, 403 when only readable")
        void pillarUpdate() {
            stored(participant(7));
            enrolledIn(7, VAWG);
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);
            onlyIn(PermissionCode.PARTICIPANT_UPDATE, WEE);
            assertThatThrownBy(() -> updateService.updateParticipant(7, change("0799 000 111", null, null))).isInstanceOf(NotFoundException.class);

            onlyIn(PermissionCode.PARTICIPANT_READ, VAWG, WEE);
            assertThatThrownBy(() -> updateService.updateParticipant(7, change("0799 000 111", null, null))).isInstanceOf(ForbiddenException.class);

            onlyIn(PermissionCode.PARTICIPANT_UPDATE, VAWG);
            assertThat(updateService.updateParticipant(7, change("0799 000 111", null, null)).getMaskedPhoneNumber()).isEqualTo("0799***111");
            verify(participantRepository).saveAndFlush(any());
        }

        @Test
        @DisplayName("re-saving the participant's own ID number is fine; another participant's → 422 DUPLICATE")
        void ownIdNumber() {
            stored(participant(7));
            assertThat(updateService.updateParticipant(7, change(null, null, "30123456")).getMaskedIdNumber()).isEqualTo("30***456");

            when(participantRepository.existsByIdNumberIgnoreCaseAndDeletedFalseAndIdNot("30999999", 7)).thenReturn(true);
            assertThatThrownBy(() -> updateService.updateParticipant(7, change(null, null, "30999999")))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        }
    }

    @Nested
    @DisplayName("the registry")
    class Registry {

        private ParticipantFiltersDto filters(final String facet) {
            ParticipantFiltersDto filters = new ParticipantFiltersDto();
            filters.setPersonWithDisability(true);
            filters.setFacet(facet);
            return filters;
        }

        @Test
        @DisplayName("a participant enrolled only in pillars the caller can't read is a 404; one not yet enrolled is visible")
        void visibility() {
            stored(participant(7));
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);
            assertThat(queryService.getParticipant(7).getPillarCodes()).isEmpty();

            enrolledIn(7, VAWG);
            assertThatThrownBy(() -> queryService.getParticipant(7)).isInstanceOf(NotFoundException.class);

            onlyIn(PermissionCode.PARTICIPANT_READ, VAWG);
            ParticipantResponseDto visible = queryService.getParticipant(7);
            assertThat(visible.getPillarCodes()).containsExactly("VAWG");
        }

        @Test
        @DisplayName("a one-pillar reader's list leaves out participants enrolled only elsewhere, and shows only readable pillars")
        void scopedList() {
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);
            when(enrolments.findParticipantsEnrolledOnlyOutside(Set.of(WEE))).thenReturn(Set.of(9));
            when(participantRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(participant(7))));
            enrolledIn(7, VAWG, WEE);

            ParticipantPageResponseDto page = queryService.listParticipants(filters(null));

            verify(enrolments).findParticipantsEnrolledOnlyOutside(Set.of(WEE));
            assertThat(page.getItems().getFirst().getPillarCodes()).containsExactly("WEE");
        }

        @Test
        @DisplayName("an all-pillar reader hides nobody")
        void allPillarList() {
            when(participantRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(participant(7))));

            queryService.listParticipants(filters(null));

            verify(enrolments, never()).findParticipantsEnrolledOnlyOutside(anyCollection());
        }

        @Test
        @DisplayName("facets come back only when asked, with every status and both flag values; an unknown facet → 422")
        void facets() {
            when(participantRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(participant(7))));
            when(participantRepository.count(any(Specification.class))).thenReturn(3L);

            assertThat(queryService.listParticipants(filters(null)).getFacets()).isNull();
            ParticipantPageResponseDto page = queryService.listParticipants(filters("status,personWithDisability"));
            assertThat(page.getFacets()).containsOnlyKeys("status", "personWithDisability");
            assertThat(page.getFacets().get("status")).containsOnlyKeys("ACTIVE", "INACTIVE");
            assertThat(page.getFacets().get("personWithDisability")).containsEntry("true", 3L).containsEntry("false", 3L);
            assertThatThrownBy(() -> queryService.listParticipants(filters("wardId"))).isInstanceOf(ValidationException.class);
        }
    }

    @Nested
    @DisplayName("field reads")
    class FieldReads {

        @Test
        @DisplayName("duplicates match the CREAW ID, the ID number and the phone after normalising its prefix")
        void duplicates() {
            Participant achieng = participant(7);
            when(participantRepository.findByPhoneNumberEndingWithAndDeletedFalse("5678")).thenReturn(List.of(achieng));
            when(participantRepository.findAllById(anyCollection())).thenReturn(List.of(achieng));

            List<DuplicateMatchDto> matches = fieldService.findDuplicates("+254 712 345 678");

            assertThat(matches).extracting(DuplicateMatchDto::matchedOn).containsExactly(DuplicateMatchDto.MatchedOn.PHONE);
            assertThat(ParticipantFieldService.normalisePhone("0712345678")).isEqualTo(ParticipantFieldService.normalisePhone("254712345678"));
            assertThatThrownBy(() -> fieldService.findDuplicates("071")).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("a duplicate match says nothing about pillars, even for a VAWG survivor")
        void noPillars() throws Exception {
            Participant survivor = participant(7);
            when(participantRepository.findByCreawIdIgnoreCaseAndDeletedFalse("C-11011407")).thenReturn(List.of(survivor));
            when(participantRepository.findAllById(anyCollection())).thenReturn(List.of(survivor));
            enrolledIn(7, VAWG);
            String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(fieldService.findDuplicates("C-11011407"));

            assertThat(json).contains("\"matchedOn\":\"CREAW_ID\"").doesNotContain("pillar").doesNotContain("enrol").doesNotContain("stage");
        }

        @Test
        @DisplayName("notEnrolledIn leaves out that pillar's participants; an unknown pillar → 404")
        void notEnrolledIn() {
            when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(WEE));
            when(enrolments.findParticipantsEnrolledIn(WEE)).thenReturn(Set.of(9));
            when(participantRepository.search(any(), anyCollection(), any())).thenReturn(new PageImpl<>(List.of()));

            fieldService.searchParticipants(fieldSearch("ach", "WEE"));
            verify(participantRepository).search(eq("%ach%"), eq(Set.of(9)), any());

            when(pillarService.findActivePillarId("NOPE")).thenReturn(Optional.empty());
            assertThatThrownBy(() -> fieldService.searchParticipants(fieldSearch(null, "NOPE")))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("one participant comes with the phone and ID number masked, and only visible enrolments")
        void masked() {
            stored(participant(7));
            enrolledIn(7, VAWG, WEE);
            onlyIn(PermissionCode.PARTICIPANT_READ, VAWG);
            var record = fieldService.getParticipant(7);

            assertThat(record.getMaskedPhone()).isEqualTo("0712***678");
            assertThat(record.getMaskedIdNumber()).isEqualTo("30***456");
            assertThat(record.getEnrolments()).extracting(ParticipantEnrolmentDto::getPillarId).containsExactly(VAWG);
        }

        @Test
        @DisplayName("a participant enrolled only in pillars the caller can't read is a 404 in the app too")
        void hiddenInTheApp() {
            stored(participant(7));
            enrolledIn(7, VAWG);
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);

            assertThatThrownBy(() -> fieldService.getParticipant(7)).isInstanceOf(NotFoundException.class);
        }
    }

}
