#!/usr/bin/env bash
# PM2 executes this script on every start/restart: build, then run Java.
set -euo pipefail
cd "$(dirname "$0")/.."
export PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1
mvn -B -q -DskipTests package
mkdir -p web
if [ ! -e web/product ]; then ln -s ../src/main/app web/product; fi
if [ ! -e web/templates ]; then ln -s ../src/main/resources/templates web/templates; fi
# Public pages, error views and admin pages use names relative to templates/.
for template in src/main/resources/templates/*; do
  view="web/$(basename "$template")"
  if [ ! -e "$view" ]; then ln -s "../$template" "$view"; fi
done
exec /usr/bin/java -Xms256m -Xmx1536m -XX:+ExitOnOutOfMemoryError \
  -jar target/ellifo-spring-boot-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=prod \
  --spring.config.additional-location=file:/home/ubuntu/ellifo/spring-config/
