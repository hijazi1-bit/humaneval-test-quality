# humaneval-test-quality

How good are the tests in HumanEval-X? We measure the original Java tests of three problems
with code coverage (JaCoCo), mutation testing (PIT) and input-space analysis (our tool).

## Run

Requires JDK 21 or newer (tested with JDK 21 and JDK 25). Maven and all the libraries are downloaded automatically on the first run, so the first run needs an internet connection. After that, a run takes less than a minute.

- Windows: `.\run.cmd`
- Mac / Linux: `sh run.sh`

If `JAVA_HOME` is set, the scripts use that JDK. Otherwise they use the `java` on the `PATH`.

The files in `results/` in this repository are the output of this command. Running it again produces the same files.

Tools: Maven 3.9.16, JUnit 6.0.3, JaCoCo 0.8.16, PIT 1.25.9.

## Results

- All the results in one table: printed at the end of the run, and saved in `results/results.csv`
- Which original tests cover each input category: `results/input_categories.csv`
- Dates with a wrong number of digits: `results/date_lengths.csv`
- Which tests catch our wrong solutions: `results/wrong_solutions.csv`
- Mutants that the original tests did not kill: `results/surviving_mutants.csv`
- Coverage: `target/site/jacoco/index.html` and `jacoco.csv`
- Mutation testing: `target/pit-reports/index.html` and `mutations.csv`

## Deliverables

- Report: [report.pdf](report.pdf)
- Slides: [presentation.pptx](presentation.pptx)
- Video: [video.mp4](video.mp4)

## Structure

| Path | What is it |
| --- | --- |
| `data/humaneval_java.jsonl.gz` | The Java part of [HumanEval-X](https://huggingface.co/datasets/zai-org/humaneval-x) (Apache 2.0), unchanged |
| `tool/EvaluationTool.java` | Our tool: loads the problems from the dataset, runs the original tests and our input cases |
| `input-cases/` | Our input categories for every problem, with the expected answers |
| `src/main/java/pXXX_name/Solution.java` | The canonical solution of problem Java/XXX, unchanged |
| `src/test/java/pXXX_name/Main.java` | The original tests of the problem, unchanged |
| `src/test/java/pXXX_name/OriginalSuiteTest.java` | Runs the original tests as a JUnit test |
| `wrong-solutions/` | Wrong solutions that pass all the original tests |
| `improved-tests/` | Our additional tests |

