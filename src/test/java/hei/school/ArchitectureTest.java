package hei.school;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Enforces the hexagonal layering: web -> service -> repository, adapters in
 * infrastructure, pure domain.
 */
@AnalyzeClasses(packages = "hei.school")
class ArchitectureTest {

    @ArchTest
    static final ArchRule webNeverReachesPortsOrAdapters =
            noClasses().that().resideInAPackage("hei.school.web..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("hei.school.repository..", "hei.school.infrastructure..");

    @ArchTest
    static final ArchRule webUsesNoSql =
            noClasses().that().resideInAPackage("hei.school.web..")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName("org.springframework.jdbc.core.JdbcTemplate");

    @ArchTest
    static final ArchRule serviceNeverReachesWebOrAdapters =
            noClasses().that().resideInAPackage("hei.school.service..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("hei.school.web..", "hei.school.infrastructure..");

    @ArchTest
    static final ArchRule serviceUsesNoSql =
            noClasses().that().resideInAPackage("hei.school.service..")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName("org.springframework.jdbc.core.JdbcTemplate");

    @ArchTest
    static final ArchRule repositoryNeverReachesWebServiceOrAdapters =
            noClasses().that().resideInAPackage("hei.school.repository..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("hei.school.web..", "hei.school.service..", "hei.school.infrastructure..");

    @ArchTest
    static final ArchRule adaptersNeverReachWeb =
            noClasses().that().resideInAPackage("hei.school.infrastructure..")
                    .should().dependOnClassesThat().resideInAPackage("hei.school.web..");

    @ArchTest
    static final ArchRule domainStaysPure =
            noClasses().that().resideInAPackage("hei.school.domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("org.springframework..", "java.sql..");

    @ArchTest
    static final ArchRule domainDependsOnNoOtherLayer =
            noClasses().that().resideInAPackage("hei.school.domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("hei.school.web..", "hei.school.service..",
                            "hei.school.repository..", "hei.school.infrastructure..");
}
