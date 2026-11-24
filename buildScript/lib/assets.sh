#!/bin/bash

set -e

DIR=app/src/main/assets/sing-box
rm -rf $DIR
mkdir -p $DIR
cd $DIR

get_latest_release() {
  local tag=""
  local auth_header=()
  if [ -n "${GITHUB_TOKEN:-}" ]; then
    auth_header=(-H "Authorization: Bearer ${GITHUB_TOKEN}")
  fi
  tag="$(curl -fsSL "${auth_header[@]}" "https://api.github.com/repos/$1/releases/latest" 2>/dev/null | # Get latest release from GitHub api
    grep '"tag_name":' |                                                                               # Get tag line
    sed -E 's/.*"([^"]+)".*/\1/' |                                                                     # Pluck JSON value
    head -n 1 || true)"
  if [ -z "$tag" ]; then
    tag="$(curl -fsSLI -o /dev/null -w '%{url_effective}' "https://github.com/$1/releases/latest" |
      sed -E 's|.*/tag/||')"
  fi
  if [ -z "$tag" ]; then
    echo "Failed to resolve latest release for $1" >&2
    return 1
  fi
  printf '%s\n' "$tag"
}

####
VERSION_GEOIP=`get_latest_release "SagerNet/sing-geoip"`
echo VERSION_GEOIP=$VERSION_GEOIP
echo -n $VERSION_GEOIP > geoip.version.txt
curl -fLSsO https://github.com/SagerNet/sing-geoip/releases/download/$VERSION_GEOIP/geoip.db
xz -9 geoip.db

####
VERSION_GEOSITE=`get_latest_release "SagerNet/sing-geosite"`
echo VERSION_GEOSITE=$VERSION_GEOSITE
echo -n $VERSION_GEOSITE > geosite.version.txt
curl -fLSsO https://github.com/SagerNet/sing-geosite/releases/download/$VERSION_GEOSITE/geosite.db
xz -9 geosite.db
