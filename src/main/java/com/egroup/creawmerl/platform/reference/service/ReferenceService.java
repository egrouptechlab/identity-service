package com.egroup.creawmerl.platform.reference.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentRequirementResponseDto;
import com.egroup.creawmerl.platform.documents.service.DocumentRequirementService;
import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.platform.programmes.service.ActivityTopicService;
import com.egroup.creawmerl.platform.programmes.service.ActivityTypeService;
import com.egroup.creawmerl.platform.projects.service.DonorService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.platform.reference.dto.ReferencePillarResponseDto;
import com.egroup.creawmerl.platform.reference.dto.ReferencesResponseDto;
import com.egroup.creawmerl.platform.reference.mapper.ReferenceListMapper;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.platform.usermanagement.service.role.RoleService;
import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import com.egroup.creawmerl.platform.participants.model.IdType;
import com.egroup.creawmerl.pillars.vawg.model.AgreementOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.MediationParty;
import com.egroup.creawmerl.pillars.vawg.model.RiskFactor;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import com.egroup.creawmerl.pillars.wee.model.BdsSupportType;
import com.egroup.creawmerl.pillars.wee.model.BusinessStatus;
import com.egroup.creawmerl.pillars.wee.model.RevenueTrend;
import com.egroup.creawmerl.pillars.wee.model.GrantUtilisation;
import com.egroup.creawmerl.pillars.wee.model.FollowUpInterval;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.wee.model.BusinessSector;
import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.RequiredDocumentStatus;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.egroup.creawmerl.platform.pillar.model.StageDisplay;
import com.egroup.creawmerl.platform.programmes.model.GroupApprovalStatus;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.DefaultRoute;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationStatus;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.GrantLifecycleStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.lookup.LookupRules.numbered;

/**
 * Builds the reference data every client reads ({@code GET /references}, mobile contract, Reference
 * data). Every signed-in user gets the same payload. This module owns no tables: it gathers
 * each list from the module that owns it and adds the config lists. Rows marked deleted are left out;
 * retired ones come back with {@code active: false}, so old records still show their label.
 *
 * <p>{@code version} is a hash of the payload itself rather than of the newest {@code updated_at}:
 * {@code updated_at} is a {@code DATETIME} with whole seconds, so two writes in one second would
 * otherwise share a version. Any change to a row or a config list changes it.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReferenceService {

    private static final int VERSION_LENGTH = 16;

    private final PillarService pillarService;
    private final PipelineService pipelineService;
    private final LocationService locationService;
    private final ActivityTypeService activityTypeService;
    private final ActivityTopicService activityTopicService;
    private final DonorService donorService;
    private final ProjectService projectService;
    private final PartnerInstitutionService partnerInstitutionService;
    private final DocumentRequirementService documentRequirementService;
    private final RoleService roleService;
    private final ReferenceProperties referenceProperties;
    private final ReferenceListMapper referenceListMapper;
    private final ObjectMapper objectMapper;

    /** Builds the payload; SecurityConfig lets only signed-in callers reach it. */
    public ReferencesResponseDto getReferences() {
        List<ReferencePillarResponseDto> pillars = listPillars();
        List<CountyNodeResponseDto> locations = locationService.listLocationTree();
        Map<String, List<ReferenceListItemResponseDto>> lists = listOptions();
        List<DocumentRequirementResponseDto> documentRequirements = documentRequirementService.listRequirements();

        String version = hashVersion(pillars, locations, lists, documentRequirements);
        return new ReferencesResponseDto(version, pillars, locations, lists, documentRequirements);
    }

    /** Every pillar that isn't deleted, with its field-pipeline stages when it has one. */
    private List<ReferencePillarResponseDto> listPillars() {
        Map<Integer, List<StageResponseDto>> stagesByPillar = pipelineService.listFieldPipelines().stream()
                .collect(Collectors.toMap(PipelineStagesResponseDto::pillarId, PipelineStagesResponseDto::stages));
        return pillarService.listPillars().stream()
                .map(pillar -> referenceListMapper.toPillarDto(pillar, stagesByPillar.get(pillar.getId())))
                .toList();
    }

    /** The role, enum and table lists, then the record values, then the config lists in the order configured. Enums in declaration order unless sorted by label. */
    private Map<String, List<ReferenceListItemResponseDto>> listOptions() {
        Map<String, List<ReferenceListItemResponseDto>> lists = new LinkedHashMap<>();
        lists.put("USER_ROLE", numbered(roleService.listRoleOptions(), referenceListMapper::toListItemDto));
        lists.put("CASE_TYPE", numbered(byLabel(CaseType.values(), CaseType::getLabel), referenceListMapper::toListItemDto));
        lists.put("BUSINESS_SECTOR", numbered(byLabel(BusinessSector.values(), BusinessSector::getLabel), referenceListMapper::toListItemDto));
        lists.put("ACTIVITY_TYPE", activityTypeService.listOptions());
        lists.put("ACTIVITY_TOPIC", activityTopicService.listOptions());
        lists.put("DONOR", donorService.listOptions());
        lists.put("PROJECT", projectService.listOptions());
        lists.put("PARTNER_INSTITUTION", partnerInstitutionService.listOptions());
        lists.put("GENDER", options(Gender.values(), Gender::getLabel));
        lists.put("AGE_BRACKET", options(AgeBracket.values(), AgeBracket::getLabel));
        lists.put("ID_TYPE", options(IdType.values(), IdType::getLabel));
        lists.put("VAWG_SERVICE_PATH", options(ServicePath.values(), ServicePath::getLabel));
        lists.put("VAWG_RISK_LEVEL", options(RiskLevel.values(), RiskLevel::getLabel));
        lists.put("VAWG_RISK_FACTOR", options(RiskFactor.values(), RiskFactor::getLabel));
        lists.put("MEDIATION_PARTY", options(MediationParty.values(), MediationParty::getLabel));
        lists.put("MEDIATION_OUTCOME", options(AgreementOutcome.values(), AgreementOutcome::getLabel));
        lists.put("WEE_BDS_SUPPORT_TYPE", options(BdsSupportType.values(), BdsSupportType::getLabel));
        lists.put("BUSINESS_STATUS", options(BusinessStatus.values(), BusinessStatus::getLabel));
        lists.put("REVENUE_TREND", options(RevenueTrend.values(), RevenueTrend::getLabel));
        lists.put("GRANT_UTILISATION", options(GrantUtilisation.values(), GrantUtilisation::getLabel));
        lists.put("FOLLOW_UP_INTERVAL", options(FollowUpInterval.values(), FollowUpInterval::getLabel));
        putRecordValueLists(lists);
        referenceProperties.lists().forEach((code, items) ->
                lists.put(code, items.stream().map(referenceListMapper::toListItemDto).toList()));
        return lists;
    }

    /** The values records store and clients send or filter by (portal contract, Enum catalogue). */
    private void putRecordValueLists(final Map<String, List<ReferenceListItemResponseDto>> lists) {
        lists.put("RECORD_STATUS", options(RecordStatus.values()));
        lists.put("USER_STATUS", options(UserStatus.values()));
        lists.put("STAFF_SERVICE", options(StaffServiceCode.values()));
        lists.put("PROFESSION_TYPE", options(ProfessionType.values()));
        lists.put("PERSON_KIND", options(PersonKind.values()));
        lists.put("STAGE_DISPLAY", options(StageDisplay.values()));
        lists.put("STAGE_EVENT_TYPE", options(StageEventType.values()));
        lists.put("STAGE_EVENT_STATUS", options(StageEventStatus.values()));
        lists.put("SOURCE_CHANNEL", options(SourceChannel.values()));
        lists.put("REFERRAL_STATUS", options(ReferralStatus.values()));
        lists.put("DOCUMENT_OWNER_TYPE", options(DocumentOwnerType.values()));
        lists.put("VERIFICATION_STATUS", options(VerificationStatus.values()));
        lists.put("REQUIRED_DOCUMENT_STATUS", options(RequiredDocumentStatus.values()));
        lists.put("GROUP_APPROVAL_STATUS", options(GroupApprovalStatus.values()));
        lists.put("AUDIT_ACTION", options(AuditAction.values()));
        lists.put("DEFAULT_ROUTE", options(DefaultRoute.values(), DefaultRoute::getLabel));
        lists.put("COUNSELLING_SESSION_TYPE", options(CounsellingSessionType.values()));
        lists.put("COURT_SESSION_TYPE", options(CourtSessionType.values()));
        lists.put("COURT_SESSION_OUTCOME", options(CourtSessionOutcome.values()));
        lists.put("COURT_STATUS", options(CourtStatus.values()));
        lists.put("MEDIATION_SESSION_OUTCOME", options(MediationSessionOutcome.values()));
        lists.put("MEDIATION_CASE_OUTCOME", options(MediationCaseOutcome.values()));
        lists.put("MEDIATION_STATUS", options(MediationStatus.values()));
        lists.put("GRANT_APPLICATION_STATUS", options(GrantApplicationStatus.values()));
        lists.put("GRANT_LIFECYCLE_STATUS", options(GrantLifecycleStatus.values(), GrantLifecycleStatus::getLabel));
        lists.put("GRADUATION_STATUS", options(GraduationStatus.values()));
    }

    /** An enum's options in declaration order: its name as the code, labelled by {@code label}. */
    private <E extends Enum<E>> List<ReferenceListItemResponseDto> options(final E[] values, final Function<E, String> label) {
        return numbered(List.of(values), (value, order) -> referenceListMapper.toListItemDto(value.name(), label.apply(value), order));
    }

    /** An enum without labels: each label is its name in sentence case ({@code PLEA_TAKEN} → {@code Plea taken}). */
    private <E extends Enum<E>> List<ReferenceListItemResponseDto> options(final E[] values) {
        return options(values, ReferenceService::sentenceCase);
    }

    private static String sentenceCase(final Enum<?> value) {
        String words = value.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /** The values in label order, as table lists are ordered by name. */
    private static <E> List<E> byLabel(final E[] values, final Function<E, String> label) {
        return Arrays.stream(values).sorted(Comparator.comparing(label)).toList();
    }

    /** The first {@code VERSION_LENGTH} characters of the SHA-256 of the parts as JSON. */
    private String hashVersion(final Object... parts) {
        try {
            return Hashing.hashSha256(objectMapper.writeValueAsString(parts)).substring(0, VERSION_LENGTH);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Reference data could not be serialised", e);
        }
    }
}
