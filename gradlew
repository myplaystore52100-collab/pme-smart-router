#!/bin/sh
# Gradle start up script for POSIX. Requires gradle/wrapper/gradle-wrapper.jar.
# If the jar is missing, run: gradle wrapper --gradle-version 8.10.2
APP_HOME=$(cd "$(dirname "$0")" && pwd)
CLASSPATH="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
if [ ! -f "$CLASSPATH" ]; then
  echo "gradle-wrapper.jar not found. Generate it with: gradle wrapper --gradle-version 8.10.2"
  exit 1
fi
exec java -classpath "$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "$@"
