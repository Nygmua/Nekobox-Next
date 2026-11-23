// SPDX-License-Identifier: GPL-3.0-or-later
package libcore

import (
	"libcore/internal/boxconfig"
	"libcore/internal/xraybridge"
)

func ParseXrayShareLink(link string) (string, error) {
	return xraybridge.ParseShareLink(link)
}

func WrapXrayOutbound(config string) (string, error) {
	return xraybridge.WrapOutbound(config)
}

func XrayShareLink(config, name string) (string, error) {
	return xraybridge.ShareLink(config, name)
}

func ValidateXrayConfig(config string) error {
	return xraybridge.ValidateConfig(config)
}

func NormalizeSingBoxConfig(config string) (string, error) {
	return boxconfig.Normalize(config, externalAssetsPath)
}
