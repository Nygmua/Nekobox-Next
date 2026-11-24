//go:build !unix

// SPDX-License-Identifier: GPL-3.0-or-later
package libcore

import "io"

func serveProtect(string, func(fd int) error) io.Closer {
	return nil
}
