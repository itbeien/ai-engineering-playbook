package cn.itbeien.power.common.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

/**
 * 全服务通用 DDD 四层隔离 + SQL 物理分离 ArchUnit 守护基类
 *
 * @author 贝恩聊架构
 */
public abstract class AbstractDddArchitectureTest {

    protected abstract String basePackage();

    protected JavaClasses importedClasses() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(basePackage());
    }

    @Test
    void domainLayerMustNotDependOnFrameworksOrOuterLayers() {
        JavaClasses classes = importedClasses();
        noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..",
                        "org.apache.ibatis..",
                        "jakarta.persistence..",
                        "..interfaces..",
                        "..application..",
                        "..infrastructure.."
                )
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void applicationLayerMustNotDependOnInterfacesLayer() {
        JavaClasses classes = importedClasses();
        noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("..interfaces..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void mybatisSqlAnnotationsAreStrictlyForbidden() {
        JavaClasses classes = importedClasses();
        noMethods()
                .should().beAnnotatedWith("org.apache.ibatis.annotations.Select")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.Insert")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.Update")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.Delete")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.SelectProvider")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.InsertProvider")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.UpdateProvider")
                .orShould().beAnnotatedWith("org.apache.ibatis.annotations.DeleteProvider")
                .allowEmptyShould(true)
                .check(classes);
    }
}
