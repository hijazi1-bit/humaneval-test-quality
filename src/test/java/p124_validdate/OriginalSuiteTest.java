package p124_validdate;

import org.junit.jupiter.api.Test;

/** Runs the original HumanEval-X test as a JUnit test, so that JaCoCo and PIT can use it. */
class OriginalSuiteTest {

    @Test
    void originalSuitePasses() {
        Main.main(new String[0]);
    }
}
