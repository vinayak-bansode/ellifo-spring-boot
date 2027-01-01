#!/usr/bin/env bash
# Run once on Ubuntu, and again after upgrading Playwright.
set -euo pipefail
cd "$(dirname "$0")/.."
mvn -B -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory="$PWD/target/playwright-libs"
sudo -n env DEBIAN_FRONTEND=noninteractive /usr/bin/java \
  -cp "$PWD/target/playwright-libs/*" com.microsoft.playwright.CLI install-deps chromium
/usr/bin/java -cp "$PWD/target/playwright-libs/*" com.microsoft.playwright.CLI install chromium
