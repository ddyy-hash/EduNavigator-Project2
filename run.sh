#!/bin/sh
# EduNavigator one-click start for macOS / Linux:  sh run.sh
cd "$(dirname "$0")" || exit 1

if ! command -v java >/dev/null 2>&1; then
  echo "Java was not found. Install JDK 17 or later from https://adoptium.net and run this script again."
  exit 1
fi

if [ ! -f target/edunavigator.jar ]; then
  echo "First run: building EduNavigator. This needs internet once and takes about a minute..."
  if command -v mvn >/dev/null 2>&1; then mvn -q -B -DskipTests package; else sh ./mvnw -q -B -DskipTests package; fi
  if [ ! -f target/edunavigator.jar ]; then
    echo "Build failed. See the messages above, or open the folder in an IDE as a Maven project."
    exit 1
  fi
fi

exec java -jar target/edunavigator.jar "$@"
