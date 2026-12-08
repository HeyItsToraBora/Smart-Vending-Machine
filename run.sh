#!/bin/sh
# Compiles and runs the Smart Vending Machine.
# Usage: ./run.sh | ./run.sh --demo | ./run.sh --benchmark [--quick] | ./run.sh --test
cd "$(dirname "$0")" || exit 1
mkdir -p out
javac -d out src/vending/*.java test/vending/*.java || exit 1
if [ "$1" = "--test" ]; then
    java -cp out vending.TestRunner
else
    java -cp out vending.Main "$@"
fi
