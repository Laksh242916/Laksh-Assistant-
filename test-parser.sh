#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p test-build
ECJ="${ECJ:-$PWD/toolchain/ecj.jar}"
java -jar "$ECJ" -source 1.8 -target 1.8 -encoding UTF-8 -d test-build \
  app/src/main/java/in/laksh/jarvis/{Command,CommandParser,SensitiveData,SafeScreenPolicy,ActionProposal,LocalPlan}.java \
  tests/ParserTest.java tests/SafetyTest.java
java -cp test-build in.laksh.jarvis.ParserTest
java -cp test-build in.laksh.jarvis.SafetyTest
