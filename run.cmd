@echo off
rem Runs the tests, code coverage (JaCoCo) and mutation testing (PIT).
rem PIT fails if a path has non-English letters, so we use the short Windows paths.
setlocal
cd /d "%~dps0"
for %%I in ("%USERPROFILE%") do set "SHORT_HOME=%%~sI"
call .\mvnw.cmd -ntp "-Dmaven.repo.local=%SHORT_HOME%\.m2\repository" clean verify %*
