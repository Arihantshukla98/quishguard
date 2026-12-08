#!/bin/sh
set -e

if [ -z "$SPRING_DATASOURCE_URL" ] && [ -n "$DATABASE_URL" ]; then
  stripped="${DATABASE_URL#postgres://}"
  stripped="${stripped#postgresql://}"

  creds="${stripped%%@*}"
  rest="${stripped#*@}"

  db_user="${creds%%:*}"
  db_pass="${creds#*:}"

  hostport="${rest%%/*}"
  dbpath="${rest#*/}"

  case "$hostport" in
    *:*) ;;
    *) hostport="${hostport}:5432" ;;
  esac

  export SPRING_DATASOURCE_URL="jdbc:postgresql://${hostport}/${dbpath}"
  export SPRING_DATASOURCE_USERNAME="${SPRING_DATASOURCE_USERNAME:-$db_user}"
  export SPRING_DATASOURCE_PASSWORD="${SPRING_DATASOURCE_PASSWORD:-$db_pass}"
fi

exec java -Djava.awt.headless=true -XX:+UseSerialGC -XX:MaxRAMPercentage=60.0 -jar /app/app.jar
