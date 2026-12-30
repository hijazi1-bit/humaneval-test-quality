@echo off
rem Runs the tests, code coverage (JaCoCo), mutation testing (PIT) and our evaluation tool.
rem PIT fails if a path has non-English letters, so we use the short Windows paths.
setlocal
cd /d "%~dps0"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
for %%I in ("%USERPROFILE%") do set "SHORT_HOME=%%~sI"
call .\mvnw.cmd -ntp "-Dmaven.repo.local=%SHORT_HOME%\.m2\repository" clean verify %*
if errorlevel 1 exit /b 1
javac -encoding UTF-8 -d target\tool-classes tool\EvaluationTool.java tool\Classifier.java
if errorlevel 1 exit /b 1
java -cp target\tool-classes EvaluationTool
