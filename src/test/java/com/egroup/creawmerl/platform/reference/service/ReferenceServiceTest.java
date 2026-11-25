package com.egroup.creawmerl.platform.reference.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentRequirementResponseDto;
import com.egroup.creawmerl.platform.documents.service.DocumentRequirementService;
import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.model.StageDisplay;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.platform.programmes.service.ActivityTopicService;
import com.egroup.creawmerl.platform.programmes.service.ActivityTypeService;
import com.egroup.creawmerl.platform.projects.service.DonorService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.platform.reference.dto.ReferencesResponseDto;
import com.egroup.creawmerl.platform.reference.mapper.ReferenceListMapper;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleResponseDto;
import com.egroup.creawmerl.platform.usermanagement.service.role.RoleService;
import com.egroup.creawmerl.pillars.wee.model.BusinessSector;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** {@code GET /references}: every owning module is mocked; the mapper and Jackson are real. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ReferenceService: GET /references")
class ReferenceServiceTest {

    @Mock
    private PillarService pillarService;
    @Mock
    private PipelineService pipelineService;
    @Mock
    private LocationService locationService;
    @Mock
    private ActivityTypeService activityTypeService;
    @Mock
    private ActivityTopicService activityTopicService;
    @Mock
    private DonorService donorService;
    @Mock
    private ProjectService projectService;
    @Mock
    private PartnerInstitutionService partnerInstitutionService;
    @Mock
    private DocumentRequirementService documentRequirementService;
    @Mock
    private RoleService roleService;
    @Spy
    private ReferenceProperties referenceProperties = new ReferenceProperties(configLists());
    @Spy
    private ReferenceListMapper referenceListMapper;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    @InjectMocks
    private ReferenceService service;

    private static Map<String, List<ConfigListItem>> configLists() {
        Map<String, List<ConfigListItem>> lists = new LinkedHashMap<>();
        lists.put("PROFESSION_SERVICE", List.of(new ConfigListItem("LEGAL", "Legal", 1, true, null)));
        lists.put("ENROLMENT_STATUS", List.of(new ConfigListItem("PENDING", "Pending", 1, true, "WEE")));
        return lists;
    }

    private static ReferenceListItemResponseDto donorOption(final String label, final boolean active) {
        return ReferenceListItemResponseDto.builder().id(3).label(label).order(1).active(active).build();
    }

    @BeforeEach
    void sources() {
        when(pillarService.listPillars()).thenReturn(List.of(
                PillarSummaryDto.builder()
                        .id(1)
                        .code("VAWG")
                        .name("VAWG pillar")
                        .active(true)
                        .stageDisplay(StageDisplay.COMPACT)
                        .build(),
                PillarSummaryDto.builder()
                        .id(5)
                        .code("WROS")
                        .name("WROS pillar")
                        .active(true)
                        .stageDisplay(StageDisplay.COMPACT)
                        .build()));
        when(pipelineService.listFieldPipelines()).thenReturn(List.of(new PipelineStagesResponseDto(6, "VAWG pathway", 1, 2,
                List.of(StageResponseDto.builder().id(46).code("INTAKE").name("Intake").stepNo(1).build()))));
        when(locationService.listLocationTree()).thenReturn(List.of(new CountyNodeResponseDto(47, "Nairobi", true, List.of())));
        when(roleService.listRoleOptions()).thenReturn(List.of(RoleResponseDto.builder().id(2).code("FIELD_OFFICER").name("Field officer").status("ACTIVE").build()));
        when(donorService.listOptions()).thenReturn(List.of(donorOption("Ford Foundation", true)));
        when(projectService.listOptions()).thenReturn(List.of(ReferenceListItemResponseDto.builder()
                .id(4).label("WEE Grants 2026").order(1).active(true).parentId(2).build()));
        when(documentRequirementService.listRequirements()).thenReturn(List.of(DocumentRequirementResponseDto.builder()
                .formCode("REGISTRATION").documentType("CONSENT_FORM").required(true).order(1).build()));
    }

    @Test
    @DisplayName("the table and enum lists come first, then the record values, then the config lists in the order configured")
    void listOrder() {
        assertThat(service.getReferences().lists().keySet()).containsExactly("USER_ROLE", "CASE_TYPE", "BUSINESS_SECTOR", "ACTIVITY_TYPE",
                "ACTIVITY_TOPIC", "DONOR", "PROJECT", "PARTNER_INSTITUTION", "GENDER", "AGE_BRACKET", "ID_TYPE",
                "VAWG_SERVICE_PATH", "VAWG_RISK_LEVEL", "VAWG_RISK_FACTOR", "MEDIATION_PARTY", "MEDIATION_OUTCOME",
                "WEE_BDS_SUPPORT_TYPE", "BUSINESS_STATUS", "REVENUE_TREND", "GRANT_UTILISATION", "FOLLOW_UP_INTERVAL",
                "RECORD_STATUS", "USER_STATUS", "STAFF_SERVICE", "PROFESSION_TYPE", "PERSON_KIND", "STAGE_DISPLAY",
                "STAGE_EVENT_TYPE", "STAGE_EVENT_STATUS", "SOURCE_CHANNEL", "REFERRAL_STATUS", "DOCUMENT_OWNER_TYPE",
                "VERIFICATION_STATUS", "REQUIRED_DOCUMENT_STATUS", "GROUP_APPROVAL_STATUS", "AUDIT_ACTION", "DEFAULT_ROUTE",
                "COUNSELLING_SESSION_TYPE", "COURT_SESSION_TYPE", "COURT_SESSION_OUTCOME", "COURT_STATUS",
                "MEDIATION_SESSION_OUTCOME", "MEDIATION_CASE_OUTCOME", "MEDIATION_STATUS", "GRANT_APPLICATION_STATUS",
                "GRANT_LIFECYCLE_STATUS", "GRADUATION_STATUS", "PROFESSION_SERVICE", "ENROLMENT_STATUS");
    }

    @Test
    @DisplayName("record values use the enum's name as the code and, without a label, its name in sentence case")
    void recordValueEnums() {
        ReferencesResponseDto references = service.getReferences();

        assertThat(references.lists().get("RECORD_STATUS")).extracting(ReferenceListItemResponseDto::getCode)
                .containsExactly("ACTIVE", "INACTIVE");
        assertThat(references.lists().get("COURT_STATUS").getFirst().getLabel()).isEqualTo("Police investigation");
        assertThat(references.lists().get("REFERRAL_STATUS").getFirst().getCode()).isEqualTo("NEW");
        assertThat(references.lists().get("DEFAULT_ROUTE").getFirst().getLabel()).isEqualTo("Mediation / ADR first");
        assertThat(references.lists().get("GRADUATION_STATUS").getLast().getOrder()).isEqualTo(4);
    }

    @Test
    @DisplayName("gender, age bracket and ID type come from their enums, in declaration order")
    void participantEnums() {
        ReferencesResponseDto references = service.getReferences();

        assertThat(references.lists().get("GENDER")).extracting(ReferenceListItemResponseDto::getCode)
                .containsExactly("FEMALE", "MALE", "INTERSEX", "PREFER_NOT_TO_SAY");
        assertThat(references.lists().get("AGE_BRACKET").getFirst().getLabel()).isEqualTo("Under 10");
        assertThat(references.lists().get("ID_TYPE").getLast().getCode()).isEqualTo("NO_ID");
    }

    @Test
    @DisplayName("the VAWG paths, risk and mediation lists come from the vawg enums, in declaration order")
    void vawgEnums() {
        ReferencesResponseDto references = service.getReferences();

        assertThat(references.lists().get("VAWG_SERVICE_PATH")).extracting(ReferenceListItemResponseDto::getCode)
                .containsExactly("COUNSELLING", "LEGAL", "MEDIATION");
        assertThat(references.lists().get("VAWG_RISK_LEVEL").getLast().getCode()).isEqualTo("SEVERE");
        assertThat(references.lists().get("VAWG_RISK_FACTOR").getFirst().getLabel()).isEqualTo("Threats to kill");
        assertThat(references.lists().get("MEDIATION_PARTY")).hasSize(6);
        assertThat(references.lists().get("MEDIATION_OUTCOME").getFirst().getCode()).isEqualTo("AGREEMENT_REACHED");
    }

    @Test
    @DisplayName("the WEE BDS lists come from the wee enums, in declaration order")
    void weeEnums() {
        ReferencesResponseDto references = service.getReferences();

        assertThat(references.lists().get("WEE_BDS_SUPPORT_TYPE")).extracting(ReferenceListItemResponseDto::getCode)
                .containsExactly("BUSINESS_COACHING", "MARKET_LINKAGE", "RECORD_KEEPING");
        assertThat(references.lists().get("FOLLOW_UP_INTERVAL").getFirst().getLabel()).isEqualTo("2 weeks");
        assertThat(references.lists()).doesNotContainKey("WEE_DISBURSEMENT_MODE");
    }

    @Test
    @DisplayName("each owner's options and the role options are served as given")
    void tableItems() {
        ReferencesResponseDto references = service.getReferences();

        assertThat(references.lists().get("DONOR")).containsExactly(donorOption("Ford Foundation", true));
        assertThat(references.lists().get("USER_ROLE").getFirst().getCode()).isEqualTo("FIELD_OFFICER");
        assertThat(references.lists().get("USER_ROLE").getFirst().getOrder()).isEqualTo(1);
        assertThat(references.locations()).extracting(CountyNodeResponseDto::name).containsExactly("Nairobi");
    }

    @Test
    @DisplayName("case types come from the enum by label, under VAWG, with their P3 flag and upper-case route")
    void caseTypes() {
        List<ReferenceListItemResponseDto> caseTypes = service.getReferences().lists().get("CASE_TYPE");

        assertThat(caseTypes).extracting(ReferenceListItemResponseDto::getCode).first().isEqualTo("CHILD_MARRIAGE");
        assertThat(caseTypes).extracting(ReferenceListItemResponseDto::getOrder).startsWith(1, 2);
        ReferenceListItemResponseDto sexualViolence = caseTypes.stream().filter(item -> item.getCode().equals("SEXUAL_VIOLENCE")).findFirst().orElseThrow();
        assertThat(sexualViolence.getParentCode()).isEqualTo("VAWG");
        assertThat(sexualViolence.getRequiresP3Prc()).isTrue();
        assertThat(sexualViolence.getDefaultRoute()).isEqualTo("COUNSELLING");
        assertThat(sexualViolence.getId()).isNull();
    }

    @Test
    @DisplayName("business sectors come from the enum by label")
    void businessSectors() {
        assertThat(service.getReferences().lists().get("BUSINESS_SECTOR")).extracting(ReferenceListItemResponseDto::getLabel)
                .startsWith("Agribusiness", "Arts & crafts").hasSize(BusinessSector.values().length);
    }

    @Test
    @DisplayName("config items are served as configured")
    void configItems() {
        ReferencesResponseDto references = service.getReferences();

        assertThat(references.lists().get("PROFESSION_SERVICE").getFirst().getCode()).isEqualTo("LEGAL");
        assertThat(references.lists().get("ENROLMENT_STATUS").getFirst().getParentCode()).isEqualTo("WEE");
    }

    @Test
    @DisplayName("every pillar is listed; only those with a field pipeline are field pillars with stages")
    void pillars() {
        var pillars = service.getReferences().pillars();

        assertThat(pillars).hasSize(2);
        assertThat(pillars.get(0).isField()).isTrue();
        assertThat(pillars.get(0).getStages()).extracting(StageResponseDto::code).containsExactly("INTAKE");
        assertThat(pillars.get(1).isField()).isFalse();
        assertThat(pillars.get(1).getStages()).isEmpty();
    }

    @Test
    @DisplayName("the version is stable while nothing changes, and follows any change, such as a retirement or a rename back")
    void version() {
        String original = service.getReferences().version();
        assertThat(original).hasSize(16);
        assertThat(service.getReferences().version()).isEqualTo(original);

        when(donorService.listOptions()).thenReturn(List.of(donorOption("Ford Foundation", false)));
        assertThat(service.getReferences().version()).isNotEqualTo(original);
        when(donorService.listOptions()).thenReturn(List.of(donorOption("Ford Foundation East Africa", true)));
        assertThat(service.getReferences().version()).isNotEqualTo(original);
        when(donorService.listOptions()).thenReturn(List.of(donorOption("Ford Foundation", true)));
        assertThat(service.getReferences().version()).isEqualTo(original);
    }

    @Test
    @DisplayName("editing a config list changes the version")
    void configChangesVersion() {
        String original = service.getReferences().version();
        when(referenceProperties.lists()).thenReturn(Map.of("PROFESSION_SERVICE", List.of(new ConfigListItem("LEGAL", "Legal aid", 1, true, null))));

        assertThat(service.getReferences().version()).isNotEqualTo(original);
    }
}
