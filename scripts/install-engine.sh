#!/bin/sh
set -eu
revision=6aabbfdc87c04c3fe383c391a2174f9d3f7b6b3c
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git init -q "$work"
git -C "$work" fetch --quiet --depth 1 https://github.com/arthurdanielp/velnacache.git "$revision"
git -C "$work" checkout -q --detach FETCH_HEAD
test "$(git -C "$work" rev-parse HEAD)" = "$revision"
mvn -B -ntp -f "$work/pom.xml" clean install
