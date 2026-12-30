#!/bin/sh
# The same as run.cmd, for Mac and Linux.
cd "$(dirname "$0")" || exit 1
if [ -n "$JAVA_HOME" ]; then PATH="$JAVA_HOME/bin:$PATH"; fi
sh mvnw -ntp clean verify "$@" || exit 1
javac -encoding UTF-8 -d target/tool-classes tool/EvaluationTool.java tool/Classifier.java || exit 1
java -cp target/tool-classes EvaluationTool
