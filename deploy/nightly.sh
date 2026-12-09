#!/usr/bin/env bash
# What the timer on your computer runs: pull a dump, then rebuild it and re-check the books.
# A failed check still keeps the dump. You need the file, and you need to know it did not balance.
set -euo pipefail
cd "$(dirname "$0")"
bash ./pull-backup.sh
bash ./restore-drill.sh
