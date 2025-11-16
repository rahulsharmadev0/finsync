# Validator Suite

This project contains a suite of validation tools.

## Modules

*   `validatorsuite-annotations`: Contains annotations for validation.
*   `validatorsuite-core`: Contains the core validation logic.
*   `validatorsuite-spring`: Contains Spring integration for the validation suite.

## How to Build

To build the JARs for this project, you can use Apache Maven.

1.  Make sure you have Maven installed.
2.  Navigate to the root directory of the project (`validatorsuite`).
3.  Run the following command:

    ```bash
    mvn clean install
    ```

This will build each module and install the JARs into your local Maven repository. The JAR files will be located in the `target` directory of each module.
