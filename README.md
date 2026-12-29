# humaneval-test-quality

How good are the tests in HumanEval-X? We measure the original Java tests of three problems
with code coverage (JaCoCo) and mutation testing (PIT).

## Run

Requires JDK 25. Maven and all the libraries are downloaded automatically on the first run.

- Windows: `.\run.cmd`
- Mac / Linux: `sh mvnw clean verify`

## Results

- Coverage: `target/site/jacoco/index.html` and `jacoco.csv`
- Mutation testing: `target/pit-reports/index.html` and `mutations.csv`

## Structure

| Path | What is it |
| --- | --- |
| `data/humaneval_java.jsonl.gz` | The Java part of [HumanEval-X](https://huggingface.co/datasets/zai-org/humaneval-x) (Apache 2.0), unchanged |
| `src/main/java/pXXX_name/Solution.java` | The canonical solution of problem Java/XXX, unchanged |
| `src/test/java/pXXX_name/Main.java` | The original tests of the problem, unchanged |
| `src/test/java/pXXX_name/OriginalSuiteTest.java` | Runs the original tests as a JUnit test |
