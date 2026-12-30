#!/usr/bin/env python3
"""Exercise the Russia routing preset through SOCKS and VLESS on localhost only."""
import json
import os
from contextlib import contextmanager, ExitStack
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import socket
import subprocess
import tempfile
import threading
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
XRAY = ROOT / "build/network/xray"
LOOPBACK = "127.0.0.1"


class Destination(BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200)
        self.end_headers()
        self.wfile.write(self.server.label.encode())

    def log_message(self, *args):
        pass


def free_port():
    with socket.socket() as sock:
        sock.bind((LOOPBACK, 0))
        return sock.getsockname()[1]


def local_redirect(tag, port):
    # Both destinations are local. Only allow the assigned test port in the test server.
    return {
        "tag": tag, "protocol": "freedom",
        "settings": {
            "redirect": f"{LOOPBACK}:{port}",
            "firewall": [
                {"action": "allow", "ip": [f"{LOOPBACK}/32"], "port": str(port)},
                {"action": "block", "delay": 0}
            ]
        }
    }


@contextmanager
def core(config):
    with tempfile.NamedTemporaryFile(mode="w", suffix=".json") as tmp:
        json.dump(config, tmp)
        tmp.flush()
        process = subprocess.Popen(
            [XRAY, "run", "-config", tmp.name],
            env=dict(os.environ, XRAY_LOCATION_ASSET=str(ASSETS))
        )
        try:
            for _ in range(120):
                if process.poll() is not None:
                    raise RuntimeError("Xray exited during startup")
                try:
                    with socket.create_connection((LOOPBACK, config["inbounds"][0]["port"]), timeout=.1):
                        break
                except OSError:
                    time.sleep(.05)
            else:
                raise RuntimeError("Xray listener did not start")
            yield
        finally:
            process.terminate()
            process.wait(timeout=5)


def verify(stack):
    endpoints = {}
    for tag in ("proxy", "direct"):
        http = stack.enter_context(ThreadingHTTPServer((LOOPBACK, 0), Destination))
        http.label = tag
        endpoints[tag] = http.server_port
        threading.Thread(target=http.serve_forever, daemon=True).start()
        stack.callback(http.shutdown)
    auth = str(uuid.uuid4())
    server = free_port()
    stack.enter_context(core({
        "log": {"loglevel": "warning"},
        "inbounds": [{
            "protocol": "vless", "listen": LOOPBACK, "port": server,
            "settings": {"decryption": "none", "clients": [{"id": auth}]}
        }],
        "outbounds": [local_redirect("destination", endpoints["proxy"])]
    }))
    client = free_port()
    template = json.loads((ASSETS / "v2ray_config_with_tun.json").read_text())
    rules = json.loads((ASSETS / "custom_routing_white_russia").read_text())
    template["routing"]["rules"] = [dict(type="field", **r) for r in rules]
    template["inbounds"] = [{"protocol": "socks", "listen": LOOPBACK, "port": client, "tag": "tun"}]
    template["outbounds"] = [
        {"tag": "proxy", "protocol": "vless",
         "settings": {"address": LOOPBACK, "port": server, "id": auth, "encryption": "none"}},
        local_redirect("direct", endpoints["direct"]),
        {"tag": "block", "protocol": "blackhole"}
    ]
    # The final two addresses match both the regional and block lists in the pinned data.
    cases = {"example.com": "proxy", "192.168.10.11": "direct", "gosuslugi.ru": "direct",
             "discord.com": "proxy", "yandexwebcache.net": "proxy", "2.19.181.43": "proxy"}
    for cycle in range(3):
        with core(template):
            for target, expected in cases.items():
                via = subprocess.check_output([
                    "curl", "-q", "-fsS", "--max-time", "8", "--noproxy", "",
                    "--proxy", f"socks5h://{LOOPBACK}:{client}", f"http://{target}/"
                ], text=True).strip()
                if via != expected:
                    raise RuntimeError(f"{target}: {via}, expected {expected}")
            print(f"Start {cycle + 1} passed {len(cases)} routing checks")


if __name__ == "__main__":
    with ExitStack() as stack:
        verify(stack)
