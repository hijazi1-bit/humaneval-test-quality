// Our tests for monotonic: cases of our table that the original tests miss.
package p057_monotonic;

import java.util.*;

public class ImprovedMain {

    static int tests = 0;
    static int failures = 0;

    static void check(String name, boolean expected, Integer... numbers) {
        tests++;
        boolean actual = new Solution().monotonic(Arrays.asList(numbers));
        if (actual != expected) {
            failures++;
            System.out.println("FAILED " + name + ": " + Arrays.toString(numbers)
                    + " expected " + expected + " but got " + actual);
        }
    }

    public static void main(String[] args) {
        check("09 two numbers", true, 7, 3);
        check("10 empty", true);

        if (failures > 0) {
            throw new AssertionError(failures + " of " + tests + " tests failed");
        }
        System.out.println("All " + tests + " tests passed");
    }
}
