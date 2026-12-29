// Our tests for valid_date: cases of our table that the original tests miss.
package p124_validdate;

public class ImprovedMain {

    static int tests = 0;
    static int failures = 0;

    static void check(String name, boolean expected, String date) {
        tests++;
        boolean actual = new Solution().validDate(date);
        if (actual != expected) {
            failures++;
            System.out.println("FAILED " + name + ": \"" + date + "\""
                    + " expected " + expected + " but got " + actual);
        }
    }

    public static void main(String[] args) {
        check("16 space at the start", false, " 03-11-2000");

        if (failures > 0) {
            throw new AssertionError(failures + " of " + tests + " tests failed");
        }
        System.out.println("All " + tests + " tests passed");
    }
}
