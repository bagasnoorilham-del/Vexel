#!/bin/sh
# Gradle wrapper launcher for VEXEL
APP_HOME="$(cd "$(dirname "$0")" && pwd -P)"
if [ -f "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" ]; then
    exec java -Xmx64m -Xms64m -jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" "$@"
elif command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
else
    echo "Gradle wrapper JAR not found and system 'gradle' is not on PATH."
    echo "Open in Android Studio or run 'gradle wrapper --gradle-version 8.7' first."
    exit 1
fi
