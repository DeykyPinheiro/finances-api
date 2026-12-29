package com.finances;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTests {

    @Test
    void verifiesModuleBoundaries() {

        ApplicationModules modules =
                ApplicationModules.of(Application.class);

        modules.verify();
    }
}