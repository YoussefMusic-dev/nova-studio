#!/bin/sh
# Compiles the pure-Java image engine on a desktop JVM and runs the pixel checks.
# Needs a JDK 17+ on PATH; no Android SDK required.
set -e
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
out=$(mktemp -d)
javac -encoding UTF-8 -d "$out" "$root"/app/src/main/java/com/nova/studio/engine/*.java "$here"/Test.java "$here"/Test2.java
java -Dfile.encoding=UTF-8 -Djava.awt.headless=true -cp "$out" Test
java -Dfile.encoding=UTF-8 -cp "$out" Test2
rm -rf "$out"
