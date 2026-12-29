#!/bin/sh
# The same as run.cmd, for Mac and Linux.
cd "$(dirname "$0")" || exit 1
if [ -n "$JAVA_HOME" ]; then PATH="$JAVA_HOME/bin:$PATH"; fi
sh mvnw -ntp clean verify "$@" && java tool/EvaluationTool.java
