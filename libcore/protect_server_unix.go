//go:build unix

// SPDX-License-Identifier: GPL-3.0-or-later
package libcore

import (
	"io"
	"log"
	"net"
	"os"
	"time"

	"golang.org/x/sys/unix"
)

// serveProtect listens on a Unix domain socket and calls protectCtl on every
// file descriptor received via SCM_RIGHTS. Unlike libneko/protect_server, it
// uses Go's net.UnixConn.ReadMsgUnix so it integrates cleanly with Go's
// netpoller without EAGAIN races or unsafe reflect access into netFD.
func serveProtect(path string, protectCtl func(fd int) error) io.Closer {
	_ = os.Remove(path)
	listener, err := net.ListenUnix("unix", &net.UnixAddr{Name: path, Net: "unix"})
	if err != nil {
		log.Printf("serveProtect listen %s: %v", path, err)
		return nil
	}
	_ = os.Chmod(path, 0777)

	go func() {
		for {
			conn, err := listener.AcceptUnix()
			if err != nil {
				return
			}
			go handleProtectConn(conn, protectCtl)
		}
	}()

	return listener
}

func handleProtectConn(conn *net.UnixConn, protectCtl func(fd int) error) {
	defer conn.Close()
	_ = conn.SetDeadline(time.Now().Add(3 * time.Second))

	buf := make([]byte, 1)
	oob := make([]byte, unix.CmsgSpace(4*4))
	_, oobn, _, _, err := conn.ReadMsgUnix(buf, oob)
	if err != nil {
		return
	}

	msgs, err := unix.ParseSocketControlMessage(oob[:oobn])
	if err != nil || len(msgs) == 0 {
		_, _ = conn.Write([]byte{0})
		return
	}

	fds, err := unix.ParseUnixRights(&msgs[0])
	if err != nil || len(fds) == 0 {
		_, _ = conn.Write([]byte{0})
		return
	}

	var protectErr error
	for _, fd := range fds {
		if protectCtl != nil && protectErr == nil {
			protectErr = protectCtl(fd)
		}
		_ = unix.Close(fd)
	}

	if protectErr != nil {
		_, _ = conn.Write([]byte{0})
	} else {
		_, _ = conn.Write([]byte{1})
	}
}
