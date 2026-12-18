package com.stacktion.textbook.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.stacktion.textbook",
                importOptions = { ImportOption.DoNotIncludeTests.class, DoNotIncludeEclipseTests.class })
class ArchitectureTest {

    // Controller → Repository 직접 의존 금지
    @ArchTest
    static final ArchRule ARCH_01 = noClasses().that().resideInAPackage("..controller..").should().dependOnClassesThat()
            .resideInAPackage("..repository..")
            .as("ARCH-01 Controller → Repository 직접 의존 금지")
            .because("데이터 접근은 Service를 거쳐야 트랜잭션과 비즈니스 규칙이 일관되게 적용되기 때문");

    // Service → Controller 의존 금지
    @ArchTest
    static final ArchRule ARCH_02 = noClasses().that().resideInAPackage("..service..").should().dependOnClassesThat()
            .resideInAPackage("..controller..")
            .as("ARCH-02 Service → Controller 의존 금지")
            .because("Service는 HTTP 계층을 몰라야 다른 Service·테스트에서 재사용할 수 있고, Controller와 순환이 생기지 않기 때문");

    // Repository → Service,Controller 의존 금지
    @ArchTest
    static final ArchRule ARCH_03 = noClasses().that().resideInAPackage("..repository..").should().dependOnClassesThat()
            .resideInAnyPackage("..service..", "..controller..")
            .as("ARCH-03 Repository → Service,Controller 의존 금지")
            .because("Repository는 가장 아래 계층으로 DB 접근만 담당하고, 여러 Service가 재사용하며 상위 계층과 순환이 생기지 않아야 하기 때문");

    // Entity → Service,Controller 의존 금지
    @ArchTest
    static final ArchRule ARCH_04 = noClasses().that().resideInAPackage("..entity..").should().dependOnClassesThat()
            .resideInAnyPackage("..service..", "..controller..")
            .as("ARCH-04 Entity → Service,Controller 의존 금지")
            .because("Entity는 모든 계층이 사용하는 도메인 모델이라, 상위 계층을 알면 순환이 생기고 특정 Service,Controller에 묶이기 때문");

    // 도메인 간 순환 의존 금지
    @ArchTest
    static final ArchRule ARCH_05 = slices().matching("com.stacktion.textbook.(*)..").should().beFreeOfCycles()
            .as("ARCH-05 도메인 간 순환 의존 금지")
            .because("순환이 있으면 한 도메인의 변경이 다른 도메인으로 번지고, 도메인을 따로 이해·테스트·분리할 수 없기 때문");

    // global → 업무 도메인 의존 제한
    @ArchTest
    static final ArchRule ARCH_06 = noClasses().that().resideInAPackage("..global..").should().dependOnClassesThat()
            .resideInAnyPackage("..book..", "..cart..", "..course..", "..member..", "..order..", "..review..")
            .as("ARCH-06 global → 업무 도메인 의존 제한")
            .because("global은 모든 도메인이 공통으로 쓰는 모듈이라, 특정 도메인에 의존하면 그 도메인과 순환이 생기고 공통 모듈 역할을 잃기 때문");

    // 클래스 명명 규칙 검증(선택)
    @ArchTest
    static final ArchRule ARCH_07_CONTROLLER = classes().that().haveSimpleNameEndingWith("Controller")
            .should().resideInAPackage("..controller..")
            .as("ARCH-07 ~Controller 클래스는 controller 패키지에 위치")
            .because("계층 규칙(ARCH-01~04)은 패키지 기준이라, 이름과 위치가 다르면 규칙 검사에서 빠지기 때문");

    @ArchTest
    static final ArchRule ARCH_07_SERVICE = classes().that().haveSimpleNameEndingWith("Service")
            .should().resideInAPackage("..service..")
            .as("ARCH-07 ~Service 클래스는 service 패키지에 위치")
            .because("계층 규칙(ARCH-01~04)은 패키지 기준이라, 이름과 위치가 다르면 규칙 검사에서 빠지기 때문");

    @ArchTest
    static final ArchRule ARCH_07_REPOSITORY = classes().that().haveSimpleNameEndingWith("Repository")
            .should().resideInAPackage("..repository..")
            .as("ARCH-07 ~Repository 클래스는 repository 패키지에 위치")
            .because("계층 규칙(ARCH-01~04)은 패키지 기준이라, 이름과 위치가 다르면 규칙 검사에서 빠지기 때문");
}
