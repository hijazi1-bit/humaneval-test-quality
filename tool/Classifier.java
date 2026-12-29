import java.time.Year;
import java.util.*;

/** Decides which of our input categories (the "category" column in input-cases) an input belongs to. */
class Classifier {

    static List<String> classify(String problem, String input) {
        return switch (problem) {
            case "p057_monotonic" -> monotonic(EvaluationTool.toNumbers(input));
            case "p126_issorted" -> isSorted(EvaluationTool.toNumbers(input));
            case "p124_validdate" -> List.of(date(input));
            default -> throw new IllegalArgumentException(problem);
        };
    }

    // ---------- Lists of numbers ----------

    /** Describes the steps of a list: U is up, D is down, E is equal. For example [1, 5, 5, 2] is "UED". */
    static String steps(List<Integer> list) {
        StringBuilder steps = new StringBuilder();
        for (int i = 1; i < list.size(); i++) {
            int compare = Integer.compare(list.get(i), list.get(i - 1));
            char step = compare > 0 ? 'U' : compare < 0 ? 'D' : 'E';
            if (steps.isEmpty() || steps.charAt(steps.length() - 1) != step) {
                steps.append(step);
            }
        }
        return steps.toString();
    }

    /** A list can belong to a few categories, for example "strictly decreasing" and "negative numbers". */
    static List<String> monotonic(List<Integer> list) {
        switch (list.size()) {
            case 0: return List.of("empty");
            case 1: return List.of("one number");
            case 2: return List.of("two numbers");
        }
        List<String> categories = new ArrayList<>();
        String steps = steps(list);
        boolean up = steps.contains("U");
        boolean down = steps.contains("D");

        if (up && down) {
            // The category is decided by the first change of direction.
            boolean upFirst = steps.indexOf('U') < steps.indexOf('D');
            if (steps.startsWith("E")) {
                categories.add(upFirst ? "equal, up, down" : "equal, down, up");
            } else if (steps.contains(upFirst ? "UED" : "DEU")) {
                categories.add(upFirst ? "up, equal, down" : "down, equal, up");
            } else {
                categories.add(upFirst ? "up then down" : "down then up");
            }
            String withoutLast = steps(list.subList(0, list.size() - 1));
            if (!(withoutLast.contains("U") && withoutLast.contains("D"))) {
                categories.add("only the last number breaks the order");
            }
        } else if (!up && !down) {
            categories.add("constant");
        } else if (steps.startsWith("E")) {
            categories.add(up ? "equal then increasing" : "equal then decreasing");
        } else if (steps.contains("E")) {
            categories.add(up ? "increasing with equal neighbours" : "decreasing with equal neighbours");
        } else {
            categories.add(up ? "strictly increasing" : "strictly decreasing");
        }

        if (Collections.min(list) < 0) {
            categories.add("negative numbers");
        }
        if (Collections.max(list) > 1_000_000) {
            categories.add("large numbers");
        }
        return categories;
    }

    static List<String> isSorted(List<Integer> list) {
        if (list.isEmpty()) {
            return List.of("empty");
        }
        if (list.size() == 1) {
            return List.of("one number");
        }
        List<String> categories = new ArrayList<>();
        String steps = steps(list);
        if (steps.contains("D")) {
            if (!steps.contains("U")) {
                categories.add(steps.startsWith("E") ? "pair then down" : "decreasing");
            } else if (steps.indexOf('D') < steps.indexOf('U')) {
                categories.add("down then up");
            } else {
                categories.add(steps.contains("UED") ? "up, pair, down" : "up then down");
            }
        } else {
            categories.add(repeatedNumbers(list));
        }

        if (list.contains(0)) {
            categories.add("with zero");
        }
        // Java keeps ready Integer objects only for -128..127, so larger numbers are a separate category.
        for (int number : new TreeSet<>(list)) {
            int times = Collections.frequency(list, number);
            if (number > 127 && times == 2) {
                categories.add("large pair");
            }
            if (number > 127 && times == 3) {
                categories.add("large triple");
            }
        }
        return categories;
    }

    /** The category of a list that never goes down, by its repeated numbers. */
    static String repeatedNumbers(List<Integer> list) {
        int pairs = 0;
        int most = 1;
        int mostRepeated = list.get(0);
        for (int number : new TreeSet<>(list)) {
            int times = Collections.frequency(list, number);
            if (times == 2) {
                pairs++;
            }
            if (times > most) {
                most = times;
                mostRepeated = number;
            }
        }
        if (most == 1) {
            return "strictly increasing";
        }
        if (most > 3) {
            return "more than three equal";
        }
        if (most == 2 && pairs > 1) {
            return "several pairs";
        }
        String name = most == 2 ? "pair" : "triple";
        if (list.size() == most) {
            return "only a " + name;
        }
        if (list.get(0) == mostRepeated) {
            return name + " at the start";
        }
        if (list.get(list.size() - 1) == mostRepeated) {
            return name + " at the end";
        }
        return name + " in the middle";
    }

    // ---------- Dates ----------

    /**
     * The shape of a date: 9 is a digit and a is a letter. For example "03-1a-2000" is "99-9a-9999".
     * A date with more than one mistake has no category, because we cannot know which mistake it tests.
     */
    static String date(String date) {
        String shape = date.replaceAll("[0-9]", "9").replaceAll("[a-zA-Z]", "a");
        return switch (shape) {
            case "99-99-9999" -> correctShape(date);
            case "" -> "empty";
            case "99/99/9999" -> "both separators wrong";
            case "99/99-9999" -> "first separator wrong";
            case "99-99/9999" -> "second separator wrong";
            case "9-9-9999" -> ifNumbersOk(date, "one digit month and day");
            case "9-99-9999" -> ifNumbersOk(date, "one digit month");
            case "99-9-9999" -> ifNumbersOk(date, "one digit day");
            case "999-99-9999" -> ifNumbersOk(date, "three digit month");
            case "99-999-9999" -> ifNumbersOk(date, "three digit day");
            case "99-99-9", "99-99-99", "99-99-999" -> ifNumbersOk(date, "year too short");
            case "99-99-99999" -> ifNumbersOk(date, "year too long");
            case "99-99", "9999-99", "99-9999" -> "missing part";
            case "99-99-9999-99" -> "extra part";
            case "99999999" -> "no separators";
            case "9999-99-99" -> "year first";
            case "-9-99-9999" -> "minus sign";
            case "9a-99-9999", "a9-99-9999", "aa-99-9999" -> "letter in the month";
            case "99-9a-9999", "99-a9-9999", "99-aa-9999" -> "letter in the day";
            case " 99-99-9999" -> "space at the start";
            case "99-99-9999 " -> "space at the end";
            default -> {
                if (shape.matches("99-99-[9a]{4}")) {
                    yield "letter in the year";
                }
                yield shape.trim().contains(" ") ? "space in the middle" : "no category";
            }
        };
    }

    static String ifNumbersOk(String date, String category) {
        String[] parts = date.split("-");
        int month = Integer.parseInt(parts[0]);
        int day = Integer.parseInt(parts[1]);
        boolean ok = month >= 1 && month <= 12 && day >= 1 && day <= lastDay(month);
        return ok ? category : "no category";
    }

    static int lastDay(int month) {
        return month == 2 ? 29 : List.of(4, 6, 9, 11).contains(month) ? 30 : 31;
    }

    /** The format is correct, so the category depends on the numbers. */
    static String correctShape(String date) {
        int month = Integer.parseInt(date.substring(0, 2));
        int day = Integer.parseInt(date.substring(3, 5));
        int year = Integer.parseInt(date.substring(6));

        if (month == 0 || day == 0 || year == 0) {
            if (month == 0 && day == 0) {
                return year == 0 ? "all zeros" : "month and day are zero";
            }
            if (year == 0) {
                return month == 0 ? "month and year are zero" : day == 0 ? "day and year are zero" : "year is zero";
            }
            return month == 0 ? "month is zero" : "day is zero";
        }
        if (month > 12) {
            return day > 31 ? "no category" : "month above 12";
        }
        if (day > 31) {
            return "day above 31";
        }
        if (month == 2) {
            if (day == 29) {
                return Year.isLeap(year) ? "last day of February" : "February 29 in a non-leap year";
            }
            return day > 29 ? "February above 29" : day == 1 ? "first day of February" : "ordinary date";
        }
        if (lastDay(month) == 30) {
            return switch (day) {
                case 1 -> "first day of a 30-day month";
                case 30 -> "last day of a 30-day month";
                case 31 -> "day 31 in a 30-day month";
                default -> "ordinary date";
            };
        }
        if (day == 31) {
            return "day 31 in a 31-day month";
        }
        return month == 1 && day == 1 ? "first day of the year" : "ordinary date";
    }
}
