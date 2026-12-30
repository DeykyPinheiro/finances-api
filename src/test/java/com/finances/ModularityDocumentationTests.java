package com.finances;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ModularityDocumentationTests {

  @Test
  void generatesModuleDocumentation() {

    var modules = ApplicationModules.of(Application.class);

    new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();

    assertThat(Path.of("target/spring-modulith-docs/components.puml")).exists().isNotEmptyFile();
  }
}
