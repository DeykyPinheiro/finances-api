package com.finances;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchIgnore;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

@ArchIgnore(reason = "ligar depois da reorganização dos pacotes")
@AnalyzeClasses(
        packages = ArquiteturaTest.BASE,
        importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    static final String BASE = "com.finances";

    @ArchTest
    static final ArchRule estruturaPadrao =
            classes()
                    .that()
                    .resideInAPackage(BASE + "..")
                    .and()
                    .resideOutsideOfPackage(BASE)
                    .should()
                    .resideInAnyPackage(
                            "..api..", "..domain..", "..application..", "..infrastructure..", "..bootstrap..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule dominioPuro =
            noClasses()
                    .that()
                    .resideInAPackage("..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "..application..",
                            "..infrastructure..",
                            "org.springframework..",
                            "jakarta.persistence..",
                            "com.fasterxml..",
                            "tools.jackson..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule aplicacaoNaoConheceInfra =
            noClasses()
                    .that()
                    .resideInAPackage("..application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("..infrastructure..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule apiNaoVazaInterno =
            noClasses()
                    .that()
                    .resideInAPackage("..api..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage("..domain..", "..application..", "..infrastructure..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule semCiclosEntreModulos =
            slices().matching(BASE + ".(*)..").should().beFreeOfCycles().allowEmptyShould(true);

    @ArchTest
    static final ArchRule modulosSoPelaApi =
            classes()
                    .should(
                            new ArchCondition<JavaClass>("acessar outros módulos só pela api") {
                                @Override
                                public void check(JavaClass origem, ConditionEvents events) {
                                    String meu = modulo(origem);
                                    if (meu == null || meu.equals("bootstrap")) return;

                                    for (Dependency dep : origem.getDirectDependenciesFromSelf()) {
                                        JavaClass alvo = dep.getTargetClass();
                                        String outro = modulo(alvo);
                                        if (outro == null || outro.equals(meu)) continue;

                                        String api = BASE + "." + outro + ".api";
                                        String pacote = alvo.getPackageName();
                                        if (!pacote.equals(api) && !pacote.startsWith(api + ".")) {
                                            events.add(SimpleConditionEvent.violated(dep, dep.getDescription()));
                                        }
                                    }
                                }
                            })
                    .allowEmptyShould(true);

    private static String modulo(JavaClass classe) {
        String pacote = classe.getPackageName();
        if (!pacote.startsWith(BASE + ".")) return null;
        return pacote.substring(BASE.length() + 1).split("\\.")[0];
    }
}