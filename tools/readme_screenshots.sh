#!/usr/bin/env bash
# Renders the real screens (English and Arabic) into docs/images with Robolectric. No device needed.
set -euo pipefail
cd "$(dirname "$0")/.."
README_SHOTS_DIR="$PWD/docs/images" tools/gw -q :app:testDebugUnitTest --tests 'app.odysseus.ReadmeScreenshotsTest' --rerun-tasks
ls docs/images
