import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;
import javax.tools.ToolProvider;

/** Measures how good the original HumanEval-X tests of our three problems are. */
public class EvaluationTool {

    /** One problem: its id in the dataset, its name in our folders, and the method that we test. */
    record Problem(String id, String name, String method) { }

    /** One row of our input tables. */
    record InputCase(String id, String category, String input, String expected) { }

    static final List<Problem> PROBLEMS = List.of(
            new Problem("Java/57", "p057_monotonic", "monotonic"),
            new Problem("Java/126", "p126_issorted", "isSorted"),
            new Problem("Java/124", "p124_validdate", "validDate"));

    static final Path DATASET = Path.of("data", "humaneval_java.jsonl.gz");
    static final Path CASES = Path.of("input-cases");
    static final Path WORK = Path.of("target", "tool");

    static final Path JACOCO = Path.of("target", "site", "jacoco", "jacoco.csv");
    static final Path PIT = Path.of("target", "pit-reports", "mutations.csv");
    static final Path RESULTS = Path.of("results", "results.csv");
    static final Path WRONG_SOLUTIONS = Path.of("wrong-solutions");
    static final Path IMPROVED_TESTS = Path.of("improved-tests");
    static final Path CATEGORY_RESULTS = Path.of("results", "input_categories.csv");
    static final Path DATE_LENGTHS = CASES.resolve("p124_validdate_lengths.csv");
    static final Path DATE_LENGTHS_RESULTS = Path.of("results", "date_lengths.csv");
    static final Path WRONG_RESULTS = Path.of("results", "wrong_solutions.csv");
    static final Path SURVIVING_MUTANTS = Path.of("results", "surviving_mutants.csv");

    public static void main(String[] args) throws Exception {
        // Every row is one measure, and every column is one problem.
        List<List<String>> table = new ArrayList<>();
        for (String title : List.of("Measure", "Original tests pass", "Lines covered (JaCoCo)",
                "Branches covered (JaCoCo)", "Mutants killed (PIT)", "Mutants survived (PIT)",
                "Mutants never executed (PIT)", "Input categories covered",
                "Wrong answers of the canonical solution")) {
            table.add(new ArrayList<>(List.of(title)));
        }
        List<String> details = new ArrayList<>();
        List<String> categories = new ArrayList<>(List.of("\"Problem\",\"Id\",\"Category\",\"Original tests\""));

        for (Problem problem : PROBLEMS) {
            Path classes = compileFromDataset(problem);
            List<InputCase> cases = readCases(problem);

            Map<String, List<String>> testsByCategory = classifyOriginalTests(problem);
            int covered = 0;
            int wrong = 0;
            for (InputCase c : cases) {
                if (!Classifier.classify(problem.name(), c.input()).contains(c.category())) {
                    throw new IllegalStateException("Our case is in the wrong category: " + c);
                }
                List<String> tests = testsByCategory.getOrDefault(c.category(), List.of());
                if (!tests.isEmpty()) {
                    covered++;
                }
                categories.add("\"" + String.join("\",\"", problem.name(), c.id(), c.category(),
                        String.join(" ", tests)) + "\"");
                String actual = runSolution(classes, problem, c.input());
                if (!c.expected().equals("unspecified") && !c.expected().equals(actual)) {
                    wrong++;
                    details.add(String.format("  %-15s case %-3s %-25s \"%s\" gives %s, expected %s",
                            problem.name(), c.id(), c.category(), c.input(), actual, c.expected()));
                }
            }

            String[] coverage = readCoverage(problem);
            table.get(0).add(problem.name());
            table.get(1).add(testsPass(classes, "Main") ? "yes" : "no");
            table.get(2).add(coverage[0]);
            table.get(3).add(coverage[1]);
            table.get(4).add(readMutationScore(problem));
            table.get(5).add(String.valueOf(countMutants(problem, "SURVIVED")));
            table.get(6).add(String.valueOf(countMutants(problem, "NO_COVERAGE")));
            table.get(7).add(covered + "/" + cases.size());
            table.get(8).add(String.valueOf(wrong));
        }

        System.out.println("\n================ RESULTS ================\n");
        Files.createDirectories(RESULTS.getParent());
        List<String> csv = new ArrayList<>();
        for (List<String> row : table) {
            System.out.printf("%-42s%-17s%-17s%-17s%n", row.toArray());
            csv.add("\"" + String.join("\",\"", row) + "\"");
        }
        Files.write(RESULTS, csv);
        Files.write(CATEGORY_RESULTS, categories);

        System.out.println("\nWhere the canonical solution is wrong:");
        details.forEach(System.out::println);
        checkDateLengths();
        checkWrongSolutions();
        saveSurvivingMutants();
        System.out.println("\nThe tables are saved in the folder " + RESULTS.getParent());
    }

    // ---------- valid_date: does the canonical solution check the number of digits? ----------

    /** Runs all the combinations of 1-3 digits for the month, 1-3 for the day and 3-5 for the year. */
    static void checkDateLengths() throws Exception {
        Problem problem = PROBLEMS.get(2);
        Path classes = WORK.resolve(problem.name());
        List<String> lines = Files.readAllLines(DATE_LENGTHS);
        List<String> csv = new ArrayList<>(List.of("\"Input\",\"Expected\",\"Canonical solution\""));
        int invalid = 0;
        int accepted = 0;
        for (String line : lines.subList(1, lines.size())) {
            String[] v = line.substring(1, line.length() - 1).split("\",\"", -1);
            String actual = runSolution(classes, problem, v[1]);
            csv.add("\"" + String.join("\",\"", v[1], v[2], actual) + "\"");
            if (v[2].equals("false")) {
                invalid++;
                if (actual.equals("true")) {
                    accepted++;
                }
            }
        }
        Files.write(DATE_LENGTHS_RESULTS, csv);
        System.out.println("\nDates with a wrong number of digits that the canonical solution accepts: "
                + accepted + "/" + invalid);
    }

    // ---------- Wrong solutions: do the tests catch them? ----------

    /** Puts every wrong solution in place of the canonical one, and runs the original tests and our tests. */
    static void checkWrongSolutions() throws Exception {
        String format = "%-17s%-30s%-17s%s%n";
        System.out.println("\nDo the tests catch the wrong solutions?");
        System.out.printf(format, "Problem", "Wrong solution", "Original tests", "Our tests");
        List<String> csv = new ArrayList<>(List.of("\"Problem\",\"Wrong solution\",\"Original tests\",\"Our tests\""));

        for (Problem problem : PROBLEMS) {
            String originalTests = originalTests(findLine(problem.id()));
            String ourTests = withoutPackage(IMPROVED_TESTS.resolve(problem.name()).resolve("ImprovedMain.java"));

            for (File file : sortedFiles(WRONG_SOLUTIONS.resolve(problem.name()))) {
                String name = file.getName().replace(".java", "");
                Path classes = compile(WORK.resolve(problem.name() + "_" + name), Map.of(
                        "Solution.java", withoutPackage(file.toPath()),
                        "Main.java", originalTests,
                        "ImprovedMain.java", ourTests));
                String original = testsPass(classes, "Main") ? "not caught" : "caught";
                String ours = testsPass(classes, "ImprovedMain") ? "not caught" : "caught";
                System.out.printf(format, problem.name(), name, original, ours);
                csv.add("\"" + String.join("\",\"", problem.name(), name, original, ours) + "\"");
            }
        }
        Files.write(WRONG_RESULTS, csv);
    }

    static File[] sortedFiles(Path folder) {
        File[] files = folder.toFile().listFiles();
        Arrays.sort(files);
        return files;
    }

    /** The code from the dataset has no package, so we remove the package line from our files too. */
    static String withoutPackage(Path file) throws IOException {
        return Files.readString(file).replaceFirst("(?m)^package .*;", "");
    }

    // ---------- Input-space analysis: which categories do the original tests cover? ----------

    /** Finds the inputs in the code of the original tests, and puts each one in its categories. */
    static Map<String, List<String>> classifyOriginalTests(Problem problem) throws IOException {
        String tests = field(findLine(problem.id()), "test");
        // A text input looks like validDate("..."), and a list looks like asList(...) or List.of(...).
        Matcher text = Pattern.compile(problem.method() + "\\(\"([^\"]*)\"").matcher(tests);
        Matcher list = Pattern.compile("(?:asList|List\\.of)\\(([^()]*)\\)").matcher(tests);
        Matcher inputs = problem.method().equals("validDate") ? text : list;

        Map<String, List<String>> testsByCategory = new HashMap<>();
        int found = 0;
        while (inputs.find()) {
            found++;
            for (String category : Classifier.classify(problem.name(), inputs.group(1))) {
                testsByCategory.computeIfAbsent(category, c -> new ArrayList<>()).add("[" + inputs.group(1) + "]");
            }
        }
        // Every test calls the method once, so this checks that we did not miss an input.
        int calls = tests.split("s\\." + problem.method() + "\\(", -1).length - 1;
        if (found != calls) {
            throw new IllegalStateException("Found " + found + " inputs in " + calls + " tests");
        }
        return testsByCategory;
    }

    // ---------- The reports of JaCoCo and PIT ----------

    /** Returns the covered lines and the covered branches, for example "22/24" and "24/34". */
    static String[] readCoverage(Problem problem) throws IOException {
        for (String line : reportLines(JACOCO)) {
            String[] v = line.split(",");
            if (v[1].equals(problem.name())) {
                int branchesMissed = Integer.parseInt(v[5]);
                int branchesCovered = Integer.parseInt(v[6]);
                int linesMissed = Integer.parseInt(v[7]);
                int linesCovered = Integer.parseInt(v[8]);
                return new String[] {linesCovered + "/" + (linesCovered + linesMissed),
                        branchesCovered + "/" + (branchesCovered + branchesMissed)};
            }
        }
        return new String[] {"not measured", "not measured"};
    }

    /** Every line of the PIT report is one mutant. A mutant that never ends also counts as killed. */
    static String readMutationScore(Problem problem) throws IOException {
        int killed = 0;
        int total = 0;
        for (String line : reportLines(PIT)) {
            String[] v = line.split(",");
            if (v[1].equals(problem.name() + ".Solution")) {
                total++;
                if (v[5].equals("KILLED") || v[5].equals("TIMED_OUT")) {
                    killed++;
                }
            }
        }
        return total == 0 ? "not measured" : killed + "/" + total;
    }

    /** Counts the mutants of a problem that have the given status in the PIT report, for example "SURVIVED". */
    static int countMutants(Problem problem, String status) throws IOException {
        int count = 0;
        for (String line : reportLines(PIT)) {
            String[] v = line.split(",");
            if (v[1].equals(problem.name() + ".Solution") && v[5].equals(status)) {
                count++;
            }
        }
        return count;
    }

    /** Saves every mutant that the original tests did not kill: its problem, line, kind of change and status. */
    static void saveSurvivingMutants() throws IOException {
        List<String> csv = new ArrayList<>(List.of("\"Problem\",\"Line\",\"Mutator\",\"Status\""));
        for (Problem problem : PROBLEMS) {
            for (String line : reportLines(PIT)) {
                String[] v = line.split(",");
                boolean killed = v[5].equals("KILLED") || v[5].equals("TIMED_OUT");
                if (v[1].equals(problem.name() + ".Solution") && !killed) {
                    String mutator = v[2].substring(v[2].lastIndexOf('.') + 1);
                    csv.add("\"" + String.join("\",\"", problem.name(), v[4], mutator, v[5]) + "\"");
                }
            }
        }
        Files.write(SURVIVING_MUTANTS, csv);
    }

    static List<String> reportLines(Path report) throws IOException {
        return Files.exists(report) ? Files.readAllLines(report) : List.of();
    }

    // ---------- Step 1: load a problem from the dataset and compile it ----------

    static Path compileFromDataset(Problem problem) throws IOException {
        String line = findLine(problem.id());
        return compile(WORK.resolve(problem.name()), Map.of(
                "Solution.java", field(line, "prompt") + field(line, "canonical_solution"),
                "Main.java", originalTests(line)));
    }

    static String originalTests(String line) {
        return "import java.util.*;\n" + field(line, "test");
    }

    /** Writes the files (name and text) to a folder, compiles them, and returns the folder. */
    static Path compile(Path folder, Map<String, String> files) throws IOException {
        Files.createDirectories(folder);
        List<String> arguments = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", folder.toString()));
        for (String name : files.keySet()) {
            arguments.add(Files.writeString(folder.resolve(name), files.get(name)).toString());
        }
        int result = ToolProvider.getSystemJavaCompiler().run(null, null, null, arguments.toArray(new String[0]));
        if (result != 0) {
            throw new IllegalStateException("Could not compile " + folder);
        }
        return folder;
    }

    /** Every line of the dataset is one problem. */
    static String findLine(String id) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(DATASET)), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (field(line, "task_id").equals(id)) {
                    return line;
                }
            }
        }
        throw new IllegalStateException(id + " is not in the dataset");
    }

    /** Returns the text of one field in a JSON line, for example "prompt": "...". */
    static String field(String line, String name) {
        String start = "\"" + name + "\": \"";
        int i = line.indexOf(start);
        if (i < 0) {
            throw new IllegalStateException("No field " + name);
        }
        i += start.length();
        StringBuilder text = new StringBuilder();
        while (line.charAt(i) != '"') {
            if (line.charAt(i) == '\\') {
                i++;
                switch (line.charAt(i)) {
                    case 'n' -> text.append('\n');
                    case 't' -> text.append('\t');
                    case '"', '\\', '/' -> text.append(line.charAt(i));
                    default -> throw new IllegalStateException("Unknown escape \\" + line.charAt(i));
                }
            } else {
                text.append(line.charAt(i));
            }
            i++;
        }
        return text.toString();
    }

    // ---------- Step 2: run a test program ----------

    /** A test program throws an AssertionError if one of its tests fails. We hide what it prints. */
    static boolean testsPass(Path classes, String testProgram) throws Exception {
        PrintStream screen = System.out;
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        try (URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()})) {
            loader.loadClass(testProgram).getMethod("main", String[].class).invoke(null, (Object) new String[0]);
            return true;
        } catch (InvocationTargetException e) {
            return false;
        } finally {
            System.setOut(screen);
        }
    }

    // ---------- Step 3: run our input cases ----------

    /** Columns: id, category, input, expected. All the values are quoted. */
    static List<InputCase> readCases(Problem problem) throws IOException {
        List<String> lines = Files.readAllLines(CASES.resolve(problem.name() + ".csv"));
        List<InputCase> cases = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] v = line.substring(1, line.length() - 1).split("\",\"", -1);
            cases.add(new InputCase(v[0], v[1], v[2], v[3]));
        }
        return cases;
    }

    /** Returns "true", "false", or the name of the exception. */
    static String runSolution(Path classes, Problem problem, String input) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()})) {
            Class<?> solution = loader.loadClass("Solution");
            Constructor<?> constructor = solution.getDeclaredConstructor();
            constructor.setAccessible(true);
            for (Method method : solution.getDeclaredMethods()) {
                if (method.getName().equals(problem.method())) {
                    method.setAccessible(true);
                    boolean isText = method.getParameterTypes()[0] == String.class;
                    Object argument = isText ? input : toNumbers(input);
                    return String.valueOf(method.invoke(constructor.newInstance(), argument));
                }
            }
            throw new IllegalStateException("No method " + problem.method());
        } catch (InvocationTargetException e) {
            return e.getCause().getClass().getSimpleName();
        }
    }

    static List<Integer> toNumbers(String input) {
        List<Integer> numbers = new ArrayList<>();
        if (!input.isEmpty()) {
            for (String number : input.split(", ")) {
                numbers.add(Integer.parseInt(number));
            }
        }
        return numbers;
    }
}
