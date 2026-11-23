#!/usr/bin/env bash
set -euo pipefail

source ../buildScript/init/env_ndk.sh

bin_dir="$(go env GOBIN)"
if [[ -z "$bin_dir" ]]; then
  gopath="$(go env GOPATH)"
  bin_dir="${gopath%%:*}/bin"
fi
export PATH="$bin_dir:$PATH"
# Cronet is linked statically into the Android JNI library.
export CGO_LDFLAGS_ALLOW='-l:libcronet\.a|-Wl,-wrap,[a-z_]+'

sing_box_version="$(go list -m -f '{{.Version}}' github.com/sagernet/sing-box)"
mihomo_version="$(go list -m -f '{{.Version}}' github.com/metacubex/mihomo)"
output="../app/libs/libcore.aar"
mkdir -p "$(dirname "$output")"

gomobile bind -v -target "${ANDROID_CORE_TARGET:-android}" -androidapi 24 -trimpath \
  -ldflags "-s -w -checklinkname=0 -X github.com/sagernet/sing-box/constant.Version=$sing_box_version -X github.com/metacubex/mihomo/constant.Version=$mihomo_version" \
  -tags "with_gvisor,with_quic,with_wireguard,with_utls,with_clash_api,with_v2ray_api,with_naive_outbound" \
  -o "$output" .
