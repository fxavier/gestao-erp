package com.erp.modulith;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Spring Modulith structure verification test.
 * 
 * This test verifies that the modular architecture is correctly implemented
 * and that module dependencies follow the defined rules:
 * 
 * - Identity module has no dependencies (foundation layer)
 * - CRM and Catalog depend only on Identity
 * - Sales and Purchasing depend on Identity, domain modules, ARAP, and Treasury
 * - ARAP and Treasury depend only on Identity
 * - Reporting has read-only access to all modules
 * 
 * These rules are enforced at compile time using Spring Modulith's @ApplicationModule
 * annotations and verified with this test.
 */
class ModulithStructureTest {

    private final ApplicationModules modules = ApplicationModules.of(com.erp.ErpApplication.class);

    @Test
    void verifiesModularStructure() {
        // Verify that all modules are correctly structured and dependencies are valid
        modules.verify();
    }

    @Test
    void shouldNotHaveCircularDependencies() {
        // Verify there are no circular dependencies between modules
        modules.verify();
    }

    @Test
    void documentsModuleStructure() {
        // Generate documentation for the module structure
        // This creates diagrams and documentation in target/modulith-docs
        new Documenter(modules)
                .writeDocumentation()
                .writeIndividualModulesAsPlantUml();
    }

}
