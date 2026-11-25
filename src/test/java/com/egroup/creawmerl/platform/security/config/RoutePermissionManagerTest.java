package com.egroup.creawmerl.platform.security.config;

import com.egroup.creawmerl.platform.security.AccessSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.security.PillarIdResolver;
import com.egroup.creawmerl.shared.security.RequestAuthorityResolver;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The route table: which permission code each route and method needs. */
@DisplayName("RoutePermissionManager: the code each route needs")
class RoutePermissionManagerTest {

    private static final int USER_ID = 7;
    private static final Map<String, Integer> PILLAR_IDS = Map.of("VAWG", 1, "WEE", 2, "SRHR", 3, "WROS", 5);

    private final RequestAuthorityResolver authorityResolver = mock(RequestAuthorityResolver.class);
    private final PillarIdResolver pillarIdResolver = codeOrId -> codeOrId.matches("\\d+")
            ? Optional.of(Integer.valueOf(codeOrId)).filter(PILLAR_IDS::containsValue)
            : Optional.ofNullable(PILLAR_IDS.get(codeOrId.toUpperCase(Locale.ROOT)));
    private final RoutePermissionManager manager = new RoutePermissionManager(authorityResolver, pillarIdResolver);

    /** "CODE" or "CODE@pillarId" for the request; empty when it is refused outright. */
    private Optional<String> codeFor(final String method, final String path) {
        return manager.findRequiredPermission(new MockHttpServletRequest(method, path))
                .map(required -> required.code().map(Enum::name).orElse("SIGNED_IN")
                        + (required.pillarId().isPresent() ? "@" + required.pillarId().getAsInt() : ""));
    }

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource({
            "GET, /pillars/vawg/legal-cases, RECORD_READ@1",
            "POST, /pillars/vawg/legal-cases/4/close, RECORD_WRITE@1",
            "POST, /pillars/vawg/legal-cases/4/documents, RECORD_WRITE@1",
            "GET, /pillars/vawg/legal-cases/4/documents/9, RECORD_READ@1",
            "POST, /pillars/vawg/legal-cases/4/documents/9/review, DOCUMENT_VERIFY@1",
            "POST, /pillars/vawg/mediation-cases/4/documents, RECORD_WRITE@1",
            "GET, /pillars/vawg/mediation-cases/4/documents/9, RECORD_READ@1",
            "POST, /pillars/vawg/mediation-cases/4/documents/9/review, DOCUMENT_VERIFY@1",
            "POST, /field-submissions/31/documents, PARTICIPANT_WRITE",
            "GET, /field-submissions/31/documents/9, PARTICIPANT_READ",
            "POST, /field-submissions/31/documents/9/review, DOCUMENT_VERIFY",
            "DELETE, /pillars/vawg/court-sessions/9, RECORD_DELETE@1",
            "PATCH, /pillars/wee/training-enrollments/3, RECORD_UPDATE@2",
            "POST, /grants, RECORD_WRITE@2",
            "POST, /grants/9/prepare, GRANT_PREPARE@2",
            "POST, /grants/9/review, GRANT_REVIEW@2",
            "POST, /grants/9/approve, GRANT_APPROVE@2",
            "POST, /grants/9/decline, RECORD_WRITE@2",
            "PATCH, /grants/9/award, RECORD_UPDATE@2",
            "GET, /pillars/wee/graduations, RECORD_READ@2",
            "POST, /pillars/wee/graduations/8/approve, GRADUATION_APPROVE@2",
            "POST, /pillars/wee/graduations/8/reject, GRADUATION_APPROVE@2",
            "GET, /pillars/1/assignees/counsellors, RECORD_READ@1",
            "POST, /field/participants/7/enrolments/WEE/records/training-placements, RECORD_WRITE@2",
            "POST, /field/participants/7/enrolments/WEE/records/training-attendance, RECORD_WRITE@2",
            "POST, /field/participants/7/enrolments/WEE/records/grant-applications, RECORD_WRITE@2",
            "POST, /field/participants/7/enrolments/WEE/records/bds-visits, RECORD_WRITE@2",
            "POST, /field/participants/7/enrolments/WEE/records/graduations, RECORD_WRITE@2",
            "GET, /pillars/WROS/enrolments, PARTICIPANT_READ@5",
            "GET, /pillars/wee/groups, PARTICIPANT_READ@2",
            "POST, /pillars/srhr/groups/3/approve, GROUP_APPROVE@3",
            "POST, /pillars/wee/groups/3/reject, GROUP_APPROVE@2",
            "POST, /pillars/wee/groups/3/members, PARTICIPANT_UPDATE@2",
            "PATCH, /pillars/srhr/groups/3/members/8, PARTICIPANT_UPDATE@3",
            "GET, /field/pillars/SRHR/groups, PARTICIPANT_READ@3",
            "POST, /field/pillars/WEE/groups, PARTICIPANT_WRITE@2",
            "GET, /field/groups/3, PARTICIPANT_READ",
            "POST, /field/groups/3/srhr-sessions, RECORD_WRITE",
            "POST, /field/groups/3/wee-training-sessions, RECORD_WRITE",
            "POST, /field/groups/3/attendance, RECORD_WRITE",
            "GET, /field/groups/3/records, RECORD_READ",
            "GET, /pillars/wee/activity-sessions, RECORD_READ@2",
            "POST, /pillars/srhr/activity-sessions, RECORD_WRITE@3",
            "PATCH, /pillars/wee/activity-sessions/8, RECORD_UPDATE@2",
            "DELETE, /pillars/srhr/activity-sessions/8, RECORD_DELETE@3",
            "POST, /pillars/wee/activity-sessions/8/restore, RECORD_DELETE@2",
            "POST, /pillars/srhr/activity-sessions/8/attendees, RECORD_WRITE@3",
            "DELETE, /pillars/wee/activity-sessions/8/attendees/9, RECORD_DELETE@2",
            "POST, /pillars/wee/activity-sessions/8/attendees/9/restore, RECORD_DELETE@2",
            "POST, /pillars/srhr/enrolments, PARTICIPANT_WRITE@3",
            "GET, /field/pillars/VAWG/enrolments, PARTICIPANT_READ@1",
            "POST, /field/participants/7/enrolments/VAWG/stage-events, PARTICIPANT_WRITE@1",
            "GET, /field/participants/7/enrolments/VAWG, PARTICIPANT_READ@1",
            "POST, /field/participants/7/enrolments, PARTICIPANT_WRITE",
            "GET, /field/participants/7/referrals, PARTICIPANT_READ",
            "POST, /field/referrals, PARTICIPANT_WRITE",
            "GET, /participants, PARTICIPANT_READ",
            "PATCH, /organisations/2, PARTICIPANT_UPDATE",
            "POST, /referrals/5/accept, PARTICIPANT_WRITE",
            "POST, /field-submissions/31/review, FIELD_SUBMISSION_REVIEW",
            "GET, /field-submissions/31, PARTICIPANT_READ",
            "GET, /assessments, RECORD_READ",
            "POST, /assessments, RECORD_WRITE",
            "PATCH, /assessments/1, RECORD_UPDATE",
            "GET, /pillars/wros/form-options, RECORD_READ@5",
            "GET, /pillars/vawg/summary, REPORT_READ@1",
            "GET, /pillars/3/summary, REPORT_READ@3",
            "GET, /pillars/wros/summary, REPORT_READ@5",
            "GET, /field/pillars/wee/summary, PARTICIPANT_READ@2",
            "DELETE, /admin/users/4, USER_DELETE",
            "POST, /admin/users/4/restore, USER_DELETE",
            "POST, /counties/3/restore, MASTER_DATA_DELETE",
            "DELETE, /projects/7, REPORT_DELETE",
            "POST, /admin/users, USER_WRITE",
            "PATCH, /admin/permission-grants/3, USER_UPDATE",
            "GET, /admin/service-assignments, USER_READ",
            "POST, /admin/service-assignments, ACCESS_MANAGE",
            "PATCH, /admin/service-assignments/3, ACCESS_MANAGE",
            "GET, /admin/pipelines, SIGNED_IN",
            "POST, /admin/professionals, MASTER_DATA_WRITE",
            "PATCH, /pillars/2, MASTER_DATA_UPDATE",
            "GET, /pillars, SIGNED_IN",
            "GET, /counties, SIGNED_IN",
            "GET, /donors/8, SIGNED_IN",
            "DELETE, /donors/8, MASTER_DATA_DELETE",
            "POST, /wards, MASTER_DATA_WRITE",
            "PATCH, /donors/8, MASTER_DATA_UPDATE",
            "GET, /projects/3, REPORT_READ",
            "HEAD, /reports, REPORT_READ",
            "PUT, /reports/1, REPORT_UPDATE",
            "GET, /audit-logs, AUDIT_READ",
            "GET, /feedback, FEEDBACK_READ",
            "GET, /feedback/91, FEEDBACK_READ",
            "GET, /feedback/91/callback, FEEDBACK_READ",
            "GET, /feedback/summary, FEEDBACK_READ",
            "PATCH, /feedback/91/follow-up, FEEDBACK_UPDATE",
            "POST, /channel/callers/identify, CHANNEL_WRITE",
            "GET, /channel/callers/ct_9f2/context, CHANNEL_READ",
            "GET, /channel/reference-data, CHANNEL_READ",
            "POST, /channel/feedback, CHANNEL_WRITE"
    })
    void codes(final String method, final String path, final String code) {
        assertThat(codeFor(method, path)).contains(code);
    }

    @Test
    @DisplayName("an unmapped route, an unusual method, an action the area lacks, or a pillar that isn't active is refused")
    void refused() {
        assertThat(codeFor("GET", "/anything-else")).isEmpty();
        assertThat(codeFor("OPTIONS", "/participants")).isEmpty();
        assertThat(codeFor("POST", "/audit-logs")).isEmpty();
        assertThat(codeFor("DELETE", "/admin/service-assignments/3")).isEmpty();
        assertThat(codeFor("PATCH", "/field-submissions/31/review")).isEmpty();
        assertThat(codeFor("GET", "/pillars/vawg/legal-cases/4/documents/9/review")).isEmpty();
        assertThat(codeFor("PATCH", "/field-submissions/31/documents/9/review")).isEmpty();
        assertThat(codeFor("GET", "/pillars/SKILLING/enrolments")).isEmpty();
        assertThat(codeFor("GET", "/pillars/99/assignees/counsellors")).isEmpty();
        assertThat(codeFor("POST", "/feedback")).isEmpty();
        assertThat(codeFor("DELETE", "/feedback/91")).isEmpty();
        assertThat(codeFor("POST", "/feedback/91/restore")).isEmpty();
        assertThat(codeFor("PATCH", "/channel/feedback")).isEmpty();
        assertThat(codeFor("DELETE", "/channel/feedback/91")).isEmpty();
    }

    @Test
    @DisplayName("a channel route needs a client session with the code: a staff session is refused even when it holds the code")
    void channelRoutesNeedAClientSession() {
        Authentication client = clientSession("CHANNEL_READ", "CHANNEL_WRITE");
        Authentication superAdmin = signedIn("CHANNEL_READ", "CHANNEL_WRITE", "FEEDBACK_READ");

        assertThat(decide(client, "GET", "/channel/callers/ct_9f2/context")).isTrue();
        assertThat(decide(client, "POST", "/channel/feedback")).isTrue();
        assertThat(decide(clientSession("CHANNEL_READ"), "POST", "/channel/feedback")).isFalse();
        assertThat(decide(superAdmin, "GET", "/channel/callers/ct_9f2/context")).isFalse();
        assertThat(decide(superAdmin, "POST", "/channel/feedback")).isFalse();
    }

    /** A session opened through {@code /auth/client-token}: its {@code AccessSession} names the client. */
    private static Authentication clientSession(final String... codes) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(USER_ID, null,
                AuthorityUtils.createAuthorityList(codes));
        authentication.setDetails(new AccessSession(USER_ID, "family-1", 3));
        return authentication;
    }

    @Test
    @DisplayName("the context path is not part of the route")
    void contextPath() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/participants");
        request.setContextPath("/api");

        assertThat(manager.findRequiredPermission(request)).flatMap(required -> required.code()).contains(PermissionCode.PARTICIPANT_READ);
    }

    @Test
    @DisplayName("a route naming a pillar needs the code for that pillar: a WEE-only reader is refused VAWG records")
    void pillarInRoute() {
        Authentication weeReader = signedIn("RECORD_READ");
        when(authorityResolver.holdsForPillar(eq(USER_ID), any(), eq(PermissionCode.RECORD_READ), eq(2))).thenReturn(true);

        assertThat(decide(weeReader, "GET", "/pillars/wee/training-enrollments")).isTrue();
        assertThat(decide(weeReader, "GET", "/pillars/vawg/legal-cases")).isFalse();
        assertThat(decide(weeReader, "GET", "/pillars/1/assignees/counsellors")).isFalse();
    }

    @Test
    @DisplayName("a route with no pillar needs the code for any pillar; without the code at all, the pillar isn't asked")
    void noPillarInRoute() {
        assertThat(decide(signedIn("PARTICIPANT_READ"), "GET", "/participants")).isTrue();
        assertThat(decide(signedIn("RECORD_READ"), "GET", "/participants")).isFalse();
        assertThat(decide(signedIn(), "GET", "/pillars/vawg/legal-cases")).isFalse();
        verifyNoInteractions(authorityResolver);
    }

    @Test
    @DisplayName("master data is read by any signed-in user, with no code; changing it still needs the area's code")
    void masterData() {
        assertThat(decide(signedIn(), "GET", "/counties")).isTrue();
        assertThat(decide(signedIn(), "GET", "/activity-types/3")).isTrue();
        assertThat(decide(signedIn(), "POST", "/counties")).isFalse();
        assertThat(decide(signedIn("MASTER_DATA_WRITE"), "POST", "/counties")).isTrue();
        verifyNoInteractions(authorityResolver);
    }

    @Test
    @DisplayName("an anonymous caller is refused, so the entry point answers 401")
    void anonymous() {
        Authentication anonymous = new AnonymousAuthenticationToken("key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

        assertThat(decide(anonymous, "GET", "/participants")).isFalse();
    }

    private static Authentication signedIn(final String... codes) {
        return new UsernamePasswordAuthenticationToken(USER_ID, null, AuthorityUtils.createAuthorityList(codes));
    }

    @SuppressWarnings("deprecation")
    private boolean decide(final Authentication authentication, final String method, final String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        return manager.check(() -> authentication, new RequestAuthorizationContext(request)).isGranted();
    }

    @Test
    @DisplayName("every controller route outside /auth and /references has a code, so none ships unguarded")
    void everyControllerRouteHasAModule() throws Exception {
        List<String> unguarded = new ArrayList<>();
        for (String route : findControllerRoutes()) {
            String[] methodAndPath = route.split(" ", 2);
            String path = methodAndPath[1].replace("{pillar}", "VAWG").replaceAll("\\{[^}]+}", "1");
            if (!path.startsWith("/auth") && !path.equals("/references") && codeFor(methodAndPath[0], path).isEmpty()) {
                unguarded.add(route);
            }
        }
        assertThat(unguarded).isEmpty();
    }

    /** "METHOD /path" for each handler method of every {@code @RestController} in the service. */
    private static List<String> findControllerRoutes() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> routes = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents("com.egroup.creawmerl")) {
            Class<?> controller = Class.forName(definition.getBeanClassName());
            RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            String prefix = base == null || base.path().length == 0 ? "" : base.path()[0];
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) {
                    continue;
                }
                List<String> paths = mapping.path().length == 0 ? List.of("") : Arrays.asList(mapping.path());
                Arrays.stream(mapping.method()).forEach(verb -> paths.forEach(path -> routes.add(verb.name() + " " + prefix + path)));
            }
        }
        assertThat(routes).hasSizeGreaterThan(50);
        return routes;
    }
}
