#!/usr/bin/env bash
# Downloads the public list sources used by tools/build_lists.py into $1.
set -euo pipefail; D=${1:?target dir}; mkdir -p "$D"; cd "$D"
GH=https://raw.githubusercontent.com
for n in porn gambling social; do curl -fsSL -o sb-$n.hosts $GH/StevenBlack/hosts/master/alternates/$n-only/hosts; done
for l in en ar; do curl -fsSL -o ldnoobw-$l.txt $GH/LDNOOBW/List-of-Dirty-Naughty-Obscene-and-Otherwise-Bad-Words/master/$l; done
