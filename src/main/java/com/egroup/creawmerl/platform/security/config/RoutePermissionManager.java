package com.egroup.creawmerl.platform.security.config;

import com.egroup.creawmerl.platform.security.AccessSession;
import com.egroup.creawmerl.shared.security.CrudAction;
import com.egroup.creawmerl.shared.security.PermissionArea;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.security.PillarIdResolver;
import com.egroup.creawmerl.shared.security.RequestAuthorityResolver;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.PathContainer;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.function.Supplier;

import static com.egroup.creawmerl.shared.security.PermissionArea.AUDIT;
import static com.egroup.creawmerl.shared.security.PermissionArea.CHANNEL;
import static com.egroup.creawmerl.shared.security.PermissionArea.FEEDBACK;
import static com.egroup.creawmerl.shared.security.PermissionArea.PARTICIPANT;
import static com.egroup.creawmerl.shared.security.PermissionArea.RECORD;
import static com.egroup.creawmerl.shared.security.PermissionArea.MASTER_DATA;
import static com.egroup.creawmerl.shared.security.PermissionArea.REPORT;
import static com.egroup.creawmerl.shared.security.PermissionArea.USER;
import static com.egroup.creawmerl.shared.security.PermissionCode.DOCUMENT_VERIFY;
import static com.egroup.creawmerl.shared.security.PermissionCode.FIELD_SUBMISSION_REVIEW;
import static com.egroup.creawmerl.shared.security.PermissionCode.GRADUATION_APPROVE;
import static com.egroup.creawmerl.shared.security.PermissionCode.GRANT_APPROVE;
import static com.egroup.creawmerl.shared.security.PermissionCode.GRANT_PREPARE;
import static com.egroup.creawmerl.shared.security.PermissionCode.GRANT_REVIEW;
import static com.egroup.creawmerl.shared.security.PermissionCode.GROUP_APPROVE;

/**
 * The one place a protected request's permission is decided. The route gives the area and the
 * HTTP method the action, so {@code GET /pillars/vawg/legal-cases} needs {@code RECORD_READ}; when
 * the route names a pillar, the code must be held for that pillar. The caller's grants are their
 * roles' active {@code role_permission} rows, loaded once per request (RequestAuthorityResolver).
 * A route in no area, an action the area lacks, or a pillar that isn't active is refused.
 */
@Component
@RequiredArgsConstructor
public class RoutePermissionManager implements AuthorizationManager<RequestAuthorizationContext> {

    private static final String RESTORE_SUFFIX = "/restore";

    /** First match wins, so a route comes before any wider pattern that also matches it. */
    private static final List<Rule> RULES = List.of(
            clientSessionOnly(CHANNEL, "/channel/**"),
            fixedPillarStep(GRANT_PREPARE, "wee", "/grants/{id}/prepare"),
            fixedPillarStep(GRANT_REVIEW, "wee", "/grants/{id}/review"),
            fixedPillarStep(GRANT_APPROVE, "wee", "/grants/{id}/approve"),
            fixedPillarStep(GRADUATION_APPROVE, "wee", "/pillars/wee/graduations/{id}/approve", "/pillars/wee/graduations/{id}/reject"),
            pillarStep(GROUP_APPROVE, "/pillars/{pillar}/groups/{id}/approve", "/pillars/{pillar}/groups/{id}/reject"),
            new Rule(parse("/pillars/{pillar}/groups/{id}/members", "/pillars/{pillar}/groups/{id}/members/{memberId}"),
                    action -> switch (action) {
                        case WRITE, UPDATE -> Optional.of(PermissionCode.PARTICIPANT_UPDATE);
                        default -> Optional.empty();
                    }, new PillarFromPath(), false),
            pillarFromPath(PARTICIPANT, "/pillars/{pillar}/groups/**"),
            pillarFromPath(RECORD, "/pillars/{pillar}/activity-sessions/**"),
            anyPillar(PARTICIPANT, "/field/groups/{id}"),
            anyPillar(RECORD, "/field/groups/{id}/**"),
            pillarFromPath(REPORT, "/pillars/{pillar}/summary"),
            fixedPillarStep(DOCUMENT_VERIFY, "vawg",
                    "/pillars/vawg/legal-cases/{id}/documents/{documentId}/review",
                    "/pillars/vawg/mediation-cases/{id}/documents/{documentId}/review"),
            fixedPillar(RECORD, "vawg", "/pillars/vawg/**"),
            fixedPillar(RECORD, "wee", "/pillars/wee/**", "/grants/**"),
            pillarFromPath(RECORD, "/pillars/{pillar}/assignees/**", "/field/participants/{id}/enrolments/{pillar}/records/**"),
            pillarFromPath(PARTICIPANT, "/pillars/{pillar}/enrolments/**", "/field/pillars/{pillar}/**",
                    "/field/participants/{id}/enrolments/{pillar}/**"),
            anyPillarStep(FIELD_SUBMISSION_REVIEW, "/field-submissions/{id}/review"),
            anyPillarStep(DOCUMENT_VERIFY, "/field-submissions/{id}/documents/{documentId}/review"),
            anyPillar(PARTICIPANT, "/participants/**", "/organisations/**", "/field/participants/**", "/referrals/**",
                    "/field/referrals/**", "/field-submissions/**"),
            fixedPillar(RECORD, "wros", "/pillars/wros/form-options"),
            anyPillar(RECORD, "/assessments/**"),
            new Rule(parse("/admin/service-assignments/**"), action -> switch (action) {
                case READ -> Optional.of(PermissionCode.USER_READ);
                case WRITE, UPDATE -> Optional.of(PermissionCode.ACCESS_MANAGE);
                case DELETE -> Optional.empty();
            }, new AnyPillar(), false),
            anyPillar(USER, "/admin/users/**", "/admin/roles/**", "/admin/role-assignments/**",
                    "/admin/permissions/**", "/admin/permission-grants/**"),
            signedInReads(MASTER_DATA, "/admin/pipelines/**", "/admin/professionals/**", "/pillars/**", "/counties/**",
                    "/sub-counties/**", "/wards/**", "/activity-types/**", "/activity-topics/**", "/donors/**",
                    "/partner-institutions/**"),
            anyPillar(REPORT, "/projects/**", "/reports/**"),
            anyPillar(FEEDBACK, "/feedback/**"),
            anyPillar(AUDIT, "/audit-logs/**"));

    private final RequestAuthorityResolver authorityResolver;
    private final PillarIdResolver pillarIdResolver;

    /** Spring Security 6.5 still declares {@code check} as the method to implement. */
    @Override
    @SuppressWarnings("deprecation")
    public AuthorizationDecision check(final Supplier<Authentication> authentication, final RequestAuthorizationContext context) {
        HttpServletRequest request = context.getRequest();
        boolean granted = findRequiredPermission(request)
                .map(required -> holds(authentication.get(), request, required))
                .orElse(false);
        return new AuthorizationDecision(granted);
    }

    /** The code the request needs, and the pillar it must be held for; empty when nothing can grant it. */
    Optional<RequiredPermission> findRequiredPermission(final HttpServletRequest request) {
        String route = request.getRequestURI().substring(request.getContextPath().length());
        Optional<CrudAction> action = findAction(request.getMethod(), route);
        if (action.isEmpty()) {
            return Optional.empty();
        }
        PathContainer path = PathContainer.parsePath(route);
        for (Rule rule : RULES) {
            Optional<PathPattern.PathMatchInfo> match = rule.match(path);
            if (match.isPresent()) {
                if (rule.signedInReads() && action.get() == CrudAction.READ) {
                    return Optional.of(RequiredPermission.signedIn());
                }
                return rule.code().apply(action.get()).flatMap(code -> withPillar(code, rule, match.get()))
                        .map(required -> rule.clientSessionOnly() ? required.forClientSessionsOnly() : required);
            }
        }
        return Optional.empty();
    }

    /** The method's action; {@code POST …/restore} brings a deleted row back, so it needs DELETE like the deletion. */
    private static Optional<CrudAction> findAction(final String method, final String route) {
        Optional<CrudAction> action = CrudAction.of(method);
        boolean restore = action.filter(CrudAction.WRITE::equals).isPresent() && route.endsWith(RESTORE_SUFFIX);
        return restore ? Optional.of(CrudAction.DELETE) : action;
    }

    /** The code alone, or with the active pillar the route names; empty when that pillar isn't active. */
    private Optional<RequiredPermission> withPillar(final PermissionCode code, final Rule rule, final PathPattern.PathMatchInfo match) {
        return switch (rule.pillar()) {
            case AnyPillar ignored -> Optional.of(RequiredPermission.anyPillar(code));
            case FixedPillar fixed -> forPillar(code, fixed.code());
            case PillarFromPath ignored -> forPillar(code, match.getUriVariables().get("pillar"));
        };
    }

    private Optional<RequiredPermission> forPillar(final PermissionCode code, final String codeOrId) {
        return pillarIdResolver.findActivePillarId(codeOrId).map(pillarId -> RequiredPermission.forPillar(code, pillarId));
    }

    private boolean holds(final Authentication authentication, final HttpServletRequest request, final RequiredPermission required) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Integer userId)) {
            return false;
        }
        if (required.clientSessionOnly() && !isClientSession(authentication)) {
            return false;
        }
        if (required.code().isEmpty()) {
            return true;
        }
        PermissionCode code = required.code().get();
        boolean heldAnywhere = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).anyMatch(code.name()::equals);
        return heldAnywhere && (required.pillarId().isEmpty()
                || authorityResolver.holdsForPillar(userId, request, code, required.pillarId().getAsInt()));
    }

    /** Opened through {@code /auth/client-token} by a third-party system, not by a person signing in. */
    private static boolean isClientSession(final Authentication authentication) {
        return authentication.getDetails() instanceof AccessSession session && session.clientId() != null;
    }

    /**
     * Routes only a third-party client session may use, such as the channels service's {@code /channel/*}: a
     * staff session is refused even when its roles hold the code.
     */
    private static Rule clientSessionOnly(final PermissionArea area, final String... patterns) {
        return new Rule(parse(patterns), action -> PermissionCode.of(area, action), new AnyPillar(), false, true);
    }

    /**
     * Setup data both clients need to be navigable (pillars, locations, lookups, partners): any signed-in
     * user reads it; changing it needs the area's code, for all pillars.
     */
    private static Rule signedInReads(final PermissionArea area, final String... patterns) {
        return new Rule(parse(patterns), action -> PermissionCode.of(area, action), new AnyPillar(), true);
    }

    /** Routes whose code may be held for any pillar. */
    private static Rule anyPillar(final PermissionArea area, final String... patterns) {
        return new Rule(parse(patterns), action -> PermissionCode.of(area, action), new AnyPillar(), false);
    }

    /** Routes of one pillar, such as {@code /pillars/vawg/…}: the code must be held for it. */
    private static Rule fixedPillar(final PermissionArea area, final String pillarCode, final String... patterns) {
        return new Rule(parse(patterns), action -> PermissionCode.of(area, action), new FixedPillar(pillarCode), false);
    }

    /** Routes whose {@code {pillar}} segment names the pillar, by code or id: the code must be held for it. */
    private static Rule pillarFromPath(final PermissionArea area, final String... patterns) {
        return new Rule(parse(patterns), action -> PermissionCode.of(area, action), new PillarFromPath(), false);
    }

    /**
     * A {@code POST} that takes one approval step: it needs that step's code for some pillar, and the
     * service checks it for the row's own pillar. Any other method is refused.
     */
    private static Rule anyPillarStep(final PermissionCode code, final String... patterns) {
        return new Rule(parse(patterns), stepCode(code), new AnyPillar(), false);
    }

    private static Rule pillarStep(final PermissionCode code, final String... patterns) {
        return new Rule(parse(patterns), stepCode(code), new PillarFromPath(), false);
    }

    /** An approval step of one pillar's records, such as a WEE grant's sign-off: the code must be held for that pillar. */
    private static Rule fixedPillarStep(final PermissionCode code, final String pillarCode, final String... patterns) {
        return new Rule(parse(patterns), stepCode(code), new FixedPillar(pillarCode), false);
    }

    private static Function<CrudAction, Optional<PermissionCode>> stepCode(final PermissionCode code) {
        return action -> Optional.of(code).filter(step -> action == CrudAction.WRITE);
    }

    private static List<PathPattern> parse(final String... patterns) {
        return Arrays.stream(patterns).map(PathPatternParser.defaultInstance::parse).toList();
    }

    /**
     * A code (none: any signed-in user), the pillar it must be held for (none: any pillar), and whether only a
     * third-party client session may use it.
     */
    record RequiredPermission(Optional<PermissionCode> code, OptionalInt pillarId, boolean clientSessionOnly) {

        static RequiredPermission signedIn() {
            return new RequiredPermission(Optional.empty(), OptionalInt.empty(), false);
        }

        static RequiredPermission anyPillar(final PermissionCode code) {
            return new RequiredPermission(Optional.of(code), OptionalInt.empty(), false);
        }

        static RequiredPermission forPillar(final PermissionCode code, final int pillarId) {
            return new RequiredPermission(Optional.of(code), OptionalInt.of(pillarId), false);
        }

        RequiredPermission forClientSessionsOnly() {
            return new RequiredPermission(code, pillarId, true);
        }
    }

    /** Where a rule's pillar comes from. */
    private sealed interface PillarSource permits AnyPillar, FixedPillar, PillarFromPath {
    }

    private record AnyPillar() implements PillarSource {
    }

    private record FixedPillar(String code) implements PillarSource {
    }

    private record PillarFromPath() implements PillarSource {
    }

    /**
     * Routes, the code an action on them needs (empty: none can), where the pillar comes from, whether any
     * signed-in user reads them, and whether only a third-party client session may use them.
     */
    private record Rule(List<PathPattern> patterns, Function<CrudAction, Optional<PermissionCode>> code, PillarSource pillar,
                        boolean signedInReads, boolean clientSessionOnly) {

        Rule(final List<PathPattern> patterns, final Function<CrudAction, Optional<PermissionCode>> code, final PillarSource pillar,
             final boolean signedInReads) {
            this(patterns, code, pillar, signedInReads, false);
        }

        Optional<PathPattern.PathMatchInfo> match(final PathContainer path) {
            return patterns.stream().map(pattern -> pattern.matchAndExtract(path)).filter(Objects::nonNull).findFirst();
        }
    }
}
