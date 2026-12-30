#!/usr/bin/env python3
"""Check the TGWS C API on loopback with CF and external requests disabled."""

import ctypes as c
from pathlib import Path
import secrets
import socket
import time


LIBRARY = Path(__file__).resolve().parents[1] / "tgwsproxy/target/debug/libtgwsproxy.so"


def load_proxy():
    proxy = c.CDLL(str(LIBRARY))
    proxy.StartProxy.argtypes = [c.c_char_p, c.c_int, c.c_char_p, c.c_char_p, c.c_int]
    proxy.StopProxy.argtypes = []
    proxy.NetworkChanged.argtypes = []
    proxy.SetCfProxyConfig.argtypes = [c.c_int, c.c_int, c.c_char_p]
    proxy.SetCfProxyConfig.restype = None
    proxy.FreeString.argtypes = [c.c_void_p]
    proxy.FreeString.restype = None
    for getter in (proxy.GetStats, proxy.GetSecretWithPrefix):
        getter.argtypes = []
        getter.restype = c.c_void_p
    proxy.SetCfProxyConfig(0, 0, b"")
    return proxy


def read_string(proxy, getter):
    pointer = getter()
    assert pointer
    try:
        return c.string_at(pointer)
    finally:
        proxy.FreeString(pointer)


def wait_active(proxy, count):
    deadline = time.monotonic() + 2
    while time.monotonic() < deadline:
        fields = read_string(proxy, proxy.GetStats).split()
        if f"active={count}".encode() in fields:
            assert b"responding=0" in fields
            return
        time.sleep(0.005)
    raise TimeoutError("Unexpected active session count")


def check(proxy, family, host):
    secret = secrets.token_hex(16).encode()
    with socket.socket(family) as occupied:
        occupied.bind((host, 0))
        occupied.listen()
        port = occupied.getsockname()[1]
        args = (host.encode(), port, b"", secret, 0)
        assert proxy.StartProxy(*args) == -3
        assert proxy.NetworkChanged() == -1
    for _ in range(5):
        assert proxy.StartProxy(*args) == 0
        try:
            assert proxy.StartProxy(*args) == -1
            with socket.create_connection((host, port), timeout=2) as old:
                wait_active(proxy, 1)
                assert proxy.NetworkChanged() == 0
                assert old.recv(1) == b""
            with socket.create_connection((host, port), timeout=2) as new:
                # Exercise the local HTTP rejection path without dialing a DC.
                new.sendall(b"GET / HTTP/1.1".ljust(64))
                assert new.makefile("rb").readline().startswith(b"HTTP/1.1 404")
            wait_active(proxy, 0)
            assert b"total=2" in read_string(proxy, proxy.GetStats).split()
            assert read_string(proxy, proxy.GetSecretWithPrefix) == b"dd" + secret
        finally:
            assert proxy.StopProxy() == 0
        assert proxy.NetworkChanged() == -1
    print(f"{host} passed 5 start, handoff and stop cycles")


if __name__ == "__main__":
    library = load_proxy()
    check(library, socket.AF_INET, "127.0.0.1")
    if socket.has_ipv6:
        check(library, socket.AF_INET6, "::1")
