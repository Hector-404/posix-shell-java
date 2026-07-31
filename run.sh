#!/bin/sh
#
# Builds and runs the shell locally.

set -e # Exit early if any commands fail

(
  cd "$(dirname "$0")" # Ensure compile steps run from the repository root
  mvn -q -B package -Ddir=/tmp/posix-shell-java-build
)

exec java --enable-native-access=ALL-UNNAMED --enable-preview -jar /tmp/posix-shell-java-build/codecrafters-shell.jar "$@"