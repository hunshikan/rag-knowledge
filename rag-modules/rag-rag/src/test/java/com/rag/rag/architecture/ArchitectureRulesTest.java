package com.rag.rag.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 架构规则测试
 * 使用 ArchUnit 验证包依赖约定，不需要 Spring 上下文
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public class ArchitectureRulesTest {

    private final JavaClasses classes = new ClassFileImporter()
            .importPackages("com.rag.rag");

    @Test
    @DisplayName("client.api 包中的类不应依赖 domain/infrastructure 中的实现类")
    void clientApiShouldNotDependOnInternalImplementation() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..client.api..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..domain..", "..infrastructure..");
        rule.check(classes);
    }

    @Test
    @DisplayName("infrastructure.config 包中的类不应依赖 domain 包中的实现类")
    void configShouldNotDependOnDomain() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..infrastructure.config..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..domain..");
        rule.check(classes);
    }

    @Test
    @DisplayName("所有 @Component 类应位于 domain 或 infrastructure 包中")
    void componentsShouldBeInCorrectPackages() {
        ArchRule rule = classes()
                .that().areAnnotatedWith(org.springframework.stereotype.Component.class)
                .should().resideInAnyPackage(
                        "..domain..", "..infrastructure.."
                );
        rule.check(classes);
    }
}
