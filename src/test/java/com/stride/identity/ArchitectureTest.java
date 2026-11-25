package com.stride.identity;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * The dependency rule, checked on every build so the structure can't drift:
 *
 * <pre>
 *   auth ─┐
 *         ├─▶ platform ─▶ shared
 *   merchant ┘
 * </pre>
 *
 * Feature modules ({@code auth}, {@code merchant}) never depend on each other; {@code platform}
 * never depends on a feature module; {@code shared} depends on nothing in this service.
 */
@AnalyzeClasses(packages = "com.stride.identity", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String AUTH = "com.stride.identity.auth..";
    private static final String MERCHANT = "com.stride.identity.merchant..";
    private static final String PLATFORM = "com.stride.identity.platform..";
    private static final String SHARED = "com.stride.identity.shared..";

    @ArchTest
    static final ArchRule sharedDependsOnNoModule = noClasses().that().resideInAPackage(SHARED)
            .should().dependOnClassesThat().resideInAnyPackage(AUTH, MERCHANT, PLATFORM)
            .because("shared is technical plumbing that knows nothing about the business");

    @ArchTest
    static final ArchRule platformDependsOnNoFeature = noClasses().that().resideInAPackage(PLATFORM)
            .should().dependOnClassesThat().resideInAnyPackage(AUTH, MERCHANT)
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
    static final ArchRule platformCapabilitiesHaveNoCycles = slices().matching("com.stride.identity.platform.(*)..")
            .should().beFreeOfCycles();
}
