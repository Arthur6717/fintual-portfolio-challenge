package com.challenge.fintual.architecture;

import com.challenge.fintual.shared.domain.annotations.UseCase;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.stereotype.Controller;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Enforces {@code .claude/rules/architecture.md} as listed in {@code testing.md}, "ArchUnit".
 *
 * <p>Only production classes are imported ({@link ImportOption.DoNotIncludeTests}): tests legitimately use
 * executors, Spring and classes of several contexts at once.
 *
 * <p>Rules about layers that do not exist yet (e.g. no context has an {@code application} class during the
 * foundation phase) use {@code allowEmptyShould(true)}, so they start enforcing as soon as the first class
 * appears instead of failing on an empty selection.
 */
@AnalyzeClasses(packages = ArchitectureTest.BASE_PACKAGE, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String BASE_PACKAGE = "com.challenge.fintual";

    /** Top-level packages that are not bounded contexts. */
    private static final Set<String> NON_CONTEXT_PACKAGES = Set.of("shared", "entrypoints");

    /** Allowed directions between contexts (architecture.md, "Between contexts"). */
    private static final Map<String, Set<String>> ALLOWED_CONTEXT_DEPENDENCIES = Map.of(
            "investors", Set.of("accounts", "portfoliomanagement"),
            "portfoliomanagement", Set.of("accounts", "marketdata"),
            "accounts", Set.of(),
            "marketdata", Set.of());

    private static final String INBOUND_PORTS = ".application.ports.in";
    private static final String ACL = ".infrastructure.acl";

    // --- layers ---

    @ArchTest
    static final ArchRule domainIsPureJava = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "org.slf4j..",
                    "..application..", "..infrastructure..", "..entrypoints..",
                    "java.util.concurrent.locks..")
            .because("the domain depends only on the JDK and top-level shared/domain, with no locks or logging "
                    + "(domain.md; research R12)");

    @ArchTest
    static final ArchRule applicationHasNoSpringNorOuterLayers = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "..infrastructure..", "..entrypoints..")
            .because("application depends only on its own domain and shared/domain; SLF4J is allowed (research R12)")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entrypointsUseOnlyInboundPorts = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".entrypoints..")
            .should().dependOnClassesThat(insideAContextButOutsideItsInboundPorts())
            .because("entrypoints reach a context only through its ports/in (architecture.md, \"Dependencies\")")
            .allowEmptyShould(true);

    // --- between contexts ---

    @ArchTest
    static final ArchRule contextsMeetOnlyThroughInboundPortsFromAcl = classes()
            .that(resideInAContext())
            .should(reachOtherContextsOnlyThroughInboundPortsFromAcl())
            .because("a context calls another only through its ports/in, from its own infrastructure/acl "
                    + "(architecture.md, \"Between contexts\")")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule contextsFollowAllowedDirections = classes()
            .that(resideInAContext())
            .should(dependOnlyOnAllowedContexts())
            .because("investors → accounts, portfoliomanagement; portfoliomanagement → accounts, marketdata; "
                    + "accounts and marketdata call no other context (architecture.md)")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule topLevelPackagesAreFreeOfCycles = slices()
            .matching(BASE_PACKAGE + ".(*)..")
            .should().beFreeOfCycles();

    // --- naming ---

    @ArchTest
    static final ArchRule useCasesLiveInUseCasesAndEndInUseCase = classes()
            .that().areAnnotatedWith(UseCase.class)
            .should().resideInAPackage("..application.usecases..")
            .andShould().haveSimpleNameEndingWith("UseCase")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllersAreNamedByResourceAndMethod = classes()
            .that().areMetaAnnotatedWith(Controller.class)
            .should().haveNameMatching(".*\\.[A-Z][A-Za-z0-9]*(Get|Post|Put|Patch|Delete)Controller")
            .andShould().resideInAPackage(BASE_PACKAGE + ".entrypoints.api..")
            .because("controllers are split by HTTP method and named <Resource><Method>Controller (api.md)")
            .allowEmptyShould(true);

    // --- ubiquitous language (NFR-004) ---

    @ArchTest
    static final ArchRule sharesAreAlwaysNamedStocks = noClasses()
            .should().haveSimpleNameContaining("Share")
            .orShould().haveSimpleNameContaining("Position")
            .because("shares are always named Stocks, and an investor's position is a Holding (NFR-004)");

    @ArchTest
    static final ArchRule portfolioPositionsAreHoldings = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".portfoliomanagement..")
            .should().haveSimpleName("Stock")
            .because("a portfolio holds Holdings by ticker; Stock is Market Data's instrument (NFR-004)");

    @ArchTest
    static final ArchRule marketInstrumentsAreStocks = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".marketdata..")
            .should().haveSimpleNameContaining("Holding")
            .because("Market Data knows stocks, never investors' holdings (FR-008, NFR-004)");

    // --- parallel execution ---

    @ArchTest
    static final ArchRule parallelExecutionOnlyInMarketDataInfrastructure = noClasses()
            .that().resideOutsideOfPackage(BASE_PACKAGE + ".marketdata.infrastructure..")
            .should().dependOnClassesThat().belongToAnyOf(CompletableFuture.class, ExecutorService.class, Executors.class)
            .because("only the context that wraps a slow external service parallelizes, inside its adapters "
                    + "(architecture.md, \"Parallel execution\"); a new such context is added here on purpose");

    // --- helpers ---

    /** The bounded context a package belongs to, if any: the first segment after the base package. */
    private static Optional<String> contextOf(String packageName) {
        if (!packageName.startsWith(BASE_PACKAGE + ".")) {
            return Optional.empty();
        }
        String rest = packageName.substring(BASE_PACKAGE.length() + 1);
        int dot = rest.indexOf('.');
        String topLevel = dot < 0 ? rest : rest.substring(0, dot);
        return NON_CONTEXT_PACKAGES.contains(topLevel) ? Optional.empty() : Optional.of(topLevel);
    }

    private static boolean isInboundPort(JavaClass javaClass, String context) {
        String inboundPorts = BASE_PACKAGE + "." + context + INBOUND_PORTS;
        String pkg = javaClass.getPackageName();
        return pkg.equals(inboundPorts) || pkg.startsWith(inboundPorts + ".");
    }

    private static boolean isAcl(JavaClass javaClass, String context) {
        String acl = BASE_PACKAGE + "." + context + ACL;
        String pkg = javaClass.getPackageName();
        return pkg.equals(acl) || pkg.startsWith(acl + ".");
    }

    private static DescribedPredicate<JavaClass> resideInAContext() {
        return DescribedPredicate.describe("reside in a bounded context",
                javaClass -> contextOf(javaClass.getPackageName()).isPresent());
    }

    private static DescribedPredicate<JavaClass> insideAContextButOutsideItsInboundPorts() {
        return DescribedPredicate.describe("are inside a bounded context but outside its ports/in",
                target -> contextOf(target.getPackageName())
                        .map(context -> !isInboundPort(target, context))
                        .orElse(false));
    }

    private static ArchCondition<JavaClass> reachOtherContextsOnlyThroughInboundPortsFromAcl() {
        return new ArchCondition<>("reach other contexts only through their ports/in, from infrastructure/acl") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String originContext = contextOf(origin.getPackageName()).orElseThrow();
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    Optional<String> targetContext = contextOf(target.getPackageName());
                    if (targetContext.isEmpty() || targetContext.get().equals(originContext)) {
                        continue;
                    }
                    if (!isInboundPort(target, targetContext.get())) {
                        events.add(SimpleConditionEvent.violated(dependency,
                                dependency.getDescription() + " reaches " + targetContext.get()
                                        + " outside its ports/in"));
                    } else if (!isAcl(origin, originContext)) {
                        events.add(SimpleConditionEvent.violated(dependency,
                                dependency.getDescription() + " calls " + targetContext.get()
                                        + " from outside " + originContext + ACL));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> dependOnlyOnAllowedContexts() {
        return new ArchCondition<>("depend only on the contexts allowed by architecture.md") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String originContext = contextOf(origin.getPackageName()).orElseThrow();
                Set<String> allowed = ALLOWED_CONTEXT_DEPENDENCIES.get(originContext);
                if (allowed == null) {
                    events.add(SimpleConditionEvent.violated(origin, "context " + originContext
                            + " has no declared dependency directions in " + ArchitectureTest.class.getSimpleName()));
                    return;
                }
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    contextOf(dependency.getTargetClass().getPackageName())
                            .filter(target -> !target.equals(originContext) && !allowed.contains(target))
                            .ifPresent(target -> events.add(SimpleConditionEvent.violated(dependency,
                                    dependency.getDescription() + ": " + originContext + " must not depend on "
                                            + target)));
                }
            }
        };
    }
}
