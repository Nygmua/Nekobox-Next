#!/usr/bin/env bash
set -euo pipefail

go install -mod=readonly golang.org/x/mobile/cmd/gobind golang.org/x/mobile/cmd/gomobile
