# Wakeb Website Automation Framework

UI Automation Testing Framework built using **Java, Selenium WebDriver, TestNG, and Maven** following the **Page Object Model (POM)** design pattern and automation best practices.

This framework is designed to be **scalable, maintainable, and environment-driven**, suitable for real-world automation projects.

---

## Tech Stack

- Java
- Selenium WebDriver
- TestNG
- Maven
- Allure Reports
- Page Object Model (POM)

---

## Project Structure

```
src
├── main
│   ├── java
│   │   ├── pages
│   │   ├── reporting
│   │   ├── listeners
│   │   └── utilities
│   │          ├── ConfigReader
│   │          ├── DriverFactory
│   │          ├── ElementActions
│   │          ├── ScreenRecorderUtil
│   │          ├── TestReportUtil
│   │          ├── Waits
│   │
│   └── resources
│       ├── Configuration.properties
│       ├── stage.properties
│       ├── uat.properties
│       └── prod.properties
│
└── test
    ├── java
    │   ├── base
    │   ├── tests
    │   ├── dataReader
    │   ├── utils
    │   └── data
    │
    └── resources
        └── TestData
             ├── prod
             ├── stage
             └── uat
```

---

## Environment Configuration

The framework supports multiple environments:

- **stage**
- **uat**
- **prod**

Environment settings are controlled using property files inside:

```
src/main/resources
```

---

### Configuration.properties

Defines the default environment and general framework settings.

```
environment=stage
browser=chrome
timeout=10
polling=500
ffmpegPath=
```

`ffmpegPath` is the FFmpeg executable that records the tests on Windows and macOS. Leave it empty to use the `ffmpeg` on
`PATH`, or set it for one run with `mvn test -DffmpegPath=/path/to/ffmpeg`. Without FFmpeg the tests run unrecorded.
macOS also needs the Screen Recording permission for the terminal or IDE that runs the tests.

---

### Example: stage.properties

Each environment has its own configuration file.

```
baseUrl=https://dashboard-stg.wakeb.tech/
username=root@wakeb.com
password=123456
```

---

## Running Tests

### Run all tests

Runs tests using the default environment defined in `Configuration.properties`.

```
mvn test
```

---

### Run tests on a specific environment

You can override the default environment using Maven command line.

Run on **Stage**

```
mvn test -Denv=stage
```

Run on **UAT**

```
mvn test -Denv=uat
```

Run on **Production**

```
mvn test -Denv=prod
```

---

### Run a specific test suite

Run **Regression Suite**

```
mvn test -DsuiteXmlFile=regression.xml
```

Run **Smoke Suite**

```
mvn test -DsuiteXmlFile=smoke.xml
```

---

### Example Full Command

```
mvn test -Denv=uat -DsuiteXmlFile=regression.xml
```

This command will:

1. Load `uat.properties`
2. Start the configured browser
3. Execute the selected test suite
4. Generate test reports

---

## Test Execution Flow

1. `BaseTests` initializes WebDriver
2. Browser configuration is loaded from properties
3. Base URL is loaded based on the selected environment
4. Tests run using Page Objects
5. Reports are generated after execution

---

## Reporting

The framework supports **Allure Reporting**.

Generate the report using:

```
allure serve allure-results
```

---

## Architecture Standard: Page Object-Centric Design (mandatory)

Page Objects are the primary implementation layer and test classes stay as thin as reasonably possible. This
applies to every existing and future module, and to new tests, maintenance, refactoring and bug fixes.

| Module | Test Class | Page Object |
|---|---|---|
| Permits | `Permits.java` | `PermitsPage.java` |
| Visitor Cars | `VisitorCars.java` | `VisitorCarsPage.java` |
| Any other module | Its test class | Its Page Object |

**Page Objects** (`src/main/java/pages/`) own everything specific to their module:

- Locators, UI interactions, navigation and waits.
- Helpers and workflows: forms, search and filtering, table operations, creating, editing and deleting records.
- Assertions and validations, as reusable `verify...` methods that use `utils.Assertions`.

Group them in sections such as Locators, Form Actions, Table, Helpers, and Assertions and Validations.

**Test classes** (`src/test/java/tests/`) contain only:

- TestNG annotations, lifecycle and `@Test` methods that read as a sequence of business actions.
- Tracking of the records a test created, and the decision whether and when to clean them up.
- Coordination between modules, and checks about the scenario itself rather than a module's UI.

**Before adding code to a test class**, ask whether it is specific to a module, uses or verifies its UI, or could be
reused by another test. If so, and it needs nothing from the test layer, it must go in the Page Object.

**Boundaries**

- `src/main/java` never depends on `src/test/java`.
- Split methods with mixed responsibilities, and never implement the same logic in both places.
- A workflow belongs to the Page Object of the module whose UI it uses, even if another module's test calls it.
- Functionality shared by several modules goes in the existing shared components. Avoid new framework layers.
- Moving only the UI steps is not enough if the helper or verification method itself stays in the test class.

---

## Best Practices Used

- Page Object Model (POM)
- Reusable Element Actions
- Centralized configuration
- Environment-based execution
- Clean and maintainable code structure
- Scalable automation framework

---

## Author

Islam Gomaa  
Senior QA Automation Engineer