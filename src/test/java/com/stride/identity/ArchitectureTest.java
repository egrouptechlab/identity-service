package com.stride.identity;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.springframework.data.repository.Repository;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * The dependency rule, checked on every build so the structure can't drift:
 *
 * <pre>
 *   auth, merchant, user, audit, reference ─▶ platform ─▶ shared
 * </pre>
 *
 * Feature modules never depend on each other; {@code platform} never depends on a feature module;
 * {@code shared} depends on nothing in this service. The larger feature modules are split into layers;
 * {@code audit} and {@code reference} are small enough to stay flat.
 */
@AnalyzeClasses(packages = "com.stride.identity", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String AUTH = "com.stride.identity.auth..";
    private static final String MERCHANT = "com.stride.identity.merchant..";
    private static final String PLATFORM = "com.stride.identity.platform..";
    private static final String SHARED = "com.stride.identity.shared..";
    private static final String USER = "com.stride.identity.user..";
    private static final String AUDIT = "com.stride.identity.audit..";
    private static final String REFERENCE = "com.stride.identity.reference..";
    private static final String[] FEATURES = {AUTH, MERCHANT, USER, AUDIT, REFERENCE};
    private static final String[] LAYERED_FEATURES = {AUTH, MERCHANT, USER};

    @ArchTest
    static final ArchRule sharedDependsOnNoModule = noClasses().that().resideInAPackage(SHARED)
            .should().dependOnClassesThat().resideInAnyPackage(AUTH, MERCHANT, USER, AUDIT, REFERENCE, PLATFORM)
            .because("shared is technical plumbing that knows nothing about the business");

    @ArchTest
    static final ArchRule platformDependsOnNoFeature = noClasses().that().resideInAPackage(PLATFORM)
            .should().dependOnClassesThat().resideInAnyPackage(FEATURES)
            .because("platform capabilities are used by features, never the other way round");

    @ArchTest
    static final ArchRule authDoesNotDependOnMerchant = noClasses().that().resideInAPackage(AUTH)
            .should().dependOnClassesThat().resideInAPackage(MERCHANT)
            .because("feature modules talk through platform, never to each other");

    @ArchTest
    static final ArchRule merchantDoesNotDependOnAuth = noClasses().that().resideInAPackage(MERCHANT)
            .should().dependOnClassesThat().resideInAPackage(AUTH)
            .because("feature modules talk through platform, never to each other (see AccountSessionControl)");

    @ArchTest
    static final ArchRule featureModulesAreIndependent = slices()
            .matching("com.stride.identity.(auth|merchant|user|audit|reference)..").namingSlices("$1")
            .should().notDependOnEachOther()
            .because("feature modules talk through platform, never to each other");

    @ArchTest
    static final ArchRule controllersAreInControllerPackages = classes().that().resideInAnyPackage(LAYERED_FEATURES)
            .and().areAnnotatedWith(RestController.class)
            .should().resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule entitiesAreInModelPackages = classes().that().resideInAnyPackage(LAYERED_FEATURES)
            .and().areAnnotatedWith(Entity.class)
            .should().resideInAPackage("..model..");

    @ArchTest
    static final ArchRule repositoriesAreInRepositoryPackages = classes().that().resideInAnyPackage(LAYERED_FEATURES)
            .and().areAssignableTo(Repository.class)
            .should().resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule platformCapabilitiesHaveNoCycles = slices().matching("com.stride.identity.platform.(*)..")
            .should().beFreeOfCycles();
}
