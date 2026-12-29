package com.finances;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ModularityDocumentationTests {

    @Test
    void generatesModuleDocumentation() {

        var modules = ApplicationModules.of(Application.class);

        new Documenter(modules)
                .writeModulesAsPlantUml()
                .writeIndividualModulesAsPlantUml();
    }
}