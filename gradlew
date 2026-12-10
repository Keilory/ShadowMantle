#!/bin/sh

APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WRAPPER_JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
WRAPPER_URL="https://raw.githubusercontent.com/gradle/gradle/v9.9.2/gradle/wrapper/gradle-wrapper.jar"
EXPECTED_WRAPPER_SHA256="621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8"

if [ ! -f "$WRAPPER_JAR" ]; then
    mkdir -p "$(dirname "$WRAPPER_JAR")"
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL "$WRAPPER_URL" -o "$WRAPPER_JAR" || exit 1
    elif command -v wget >/dev/null 2>&1; then
        wget -q "$WRAPPER_URL" -O "$WRAPPER_JAR" || exit 1
    else
        echo "ERROR: curl or wget is required to bootstrap the Gradle Wrapper." >&2
        exit 1
    fi
fi

if command -v sha256sum >/dev/null 2>&1; then
    ACTUAL_WRAPPER_SHA256=$(sha256sum "$WRAPPER_JAR" | awk '{print $1}')
elif command -v shasum >/dev/null 2>&1; then
    ACTUAL_WRAPPER_SHA256=$(shasum -a 256 "$WRAPPER_JAR" | awk '{print $1}')
else
    echo "ERROR: sha256sum or shasum is required to verify the Gradle Wrapper JAR." >&2
    exit 1
fi

if [ "$ACTUAL_WRAPPER_SHA256" != "$EXPECTED_WRAPPER_SHA256" ]; then
    echo "ERROR: Gradle Wrapper JAR checksum mismatch." >&2
    echo "Expected: $EXPECTED_WRAPPER_SHA256" >&2
    echo "Actual:   $ACTUAL_WRAPPER_SHA256" >&2
    exit 1
fi

if [ -n "$JAVA_HOME" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD=java
fi

if ! command -v "$JAVACMD" >/dev/null 2>&1 && [ ! -x "$JAVACMD" ]; then
    echo "ERROR: Java 21 is required. Set JAVA_HOME or add Java to PATH." >&2
    exit 1
fi

exec "$JAVACMD" -jar "$WRAPPER_JAR" "$@"
