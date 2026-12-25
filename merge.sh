#!/bin/sh
cd "$(dirname "$0")" || exit 1
exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" tools/workflow/Merge.java
