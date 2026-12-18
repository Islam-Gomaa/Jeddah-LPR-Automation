# Project rules

**Page Object-centric architecture (mandatory, all modules):** put everything specific to a module in its Page Object
under `src/main/java/pages/`: locators, UI operations, helpers, workflows, and assertions as `verify...` methods that use
`utils.Assertions`. Test classes stay thin: `@Test` methods, lifecycle, tracking of the records they created, cleanup
decisions and coordination between modules. `src/main/java` never depends on `src/test/java`.

Read the full standard in `README.md`, section "Architecture Standard", before adding or changing a test.
