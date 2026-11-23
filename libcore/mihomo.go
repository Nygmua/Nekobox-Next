// SPDX-License-Identifier: GPL-3.0-or-later
package libcore

import "libcore/internal/mihomobridge"

func ValidateMihomoConfig(config string) error {
	return mihomobridge.ValidateConfig(config)
}

func WrapMihomoProxy(raw string) (string, error) {
	return mihomobridge.WrapProxy(raw)
}

func VersionMihomo() string {
	return mihomobridge.Version()
}
