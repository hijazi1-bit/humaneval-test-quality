// Our tests for is_sorted: the 13 cases of our table that the original tests miss.
package p126_issorted;

import java.util.*;

public class ImprovedMain {

    static int failures = 0;

    static void check(String name, boolean expected, Integer... numbers) {
        String actual;
        try {
            actual = String.valueOf(new Solution().isSorted(Arrays.asList(numbers)));
        } catch (RuntimeException e) {
            actual = e.getClass().getSimpleName();
        }
        if (!actual.equals(String.valueOf(expected))) {
            failures++;
            System.out.println("FAILED " + name + ": " + Arrays.toString(numbers)
                    + " expected " + expected + " but got " + actual);
        }
    }

    public static void main(String[] args) {
        check("02 pair at the end", true, 1, 3, 3);
        check("03 pair at the start", true, 3, 3, 6);
        check("04 only a pair", true, 4, 4);
        check("08 with zero", true, 0, 1, 2);
        check("09 large pair", true, 1000, 1000);
        check("12 up, pair, down", false, 1, 5, 5, 2);
        check("13 pair, down", false, 5, 5, 2);
        check("14 down, up", false, 5, 1, 4);
        check("15 triple at the start", false, 2, 2, 2, 5);
        check("17 triple at the end", false, 1, 5, 5, 5);
        check("18 only a triple", false, 3, 3, 3);
        check("19 large triple", false, 1000, 1000, 1000);
        check("20 more than three", false, 1, 4, 4, 4, 4, 6);

        if (failures > 0) {
            throw new AssertionError(failures + " of 13 tests failed");
        }
        System.out.println("All 13 tests passed");
    }
}
