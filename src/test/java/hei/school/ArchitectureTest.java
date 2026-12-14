package hei.school;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Enforces Controller -> Service -> Repository layering.
 */
@AnalyzeClasses(packages = "hei.school")
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersNeverReachRepositories =
            noClasses().that().haveSimpleNameEndingWith("Controller")
                    .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository");

    @ArchTest
    static final ArchRule controllersUseNoSql =
            noClasses().that().haveSimpleNameEndingWith("Controller")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName("org.springframework.jdbc.core.JdbcTemplate");

    @ArchTest
    static final ArchRule servicesUseNoSql =
            noClasses().that().haveSimpleNameEndingWith("Service")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName("org.springframework.jdbc.core.JdbcTemplate");

    @ArchTest
    static final ArchRule servicesDoNotDependOnControllers =
            noClasses().that().resideInAPackage("hei.school.application..")
                    .should().dependOnClassesThat().haveSimpleNameEndingWith("Controller");

    @ArchTest
    static final ArchRule jdbcAdaptersDependOnNoService =
            noClasses().that().haveSimpleNameStartingWith("Jdbc")
                    .should().dependOnClassesThat().haveSimpleNameEndingWith("Service");

    @ArchTest
    static final ArchRule domainStaysPure =
            noClasses().that().resideInAPackage("hei.school.domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("org.springframework..", "java.sql..");
}
