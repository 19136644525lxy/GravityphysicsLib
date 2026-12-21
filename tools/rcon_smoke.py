"""Small RCON smoke driver for the GravityPhysicsLib dev server."""

import socket
import struct
import sys
import time
from pathlib import Path


class Rcon:
    def __init__(self, host: str, port: int, password: str):
        self.sock = socket.create_connection((host, port), timeout=5)
        self.sock.settimeout(5)
        self.next_id = 1
        self._send(3, password)
        response = self._read()
        if response is None or response[0] == -1:
            raise RuntimeError("RCON authentication failed")
        print("authenticated")

    def _send(self, packet_type: int, payload: str) -> int:
        packet_id = self.next_id
        self.next_id += 1
        body = struct.pack("<ii", packet_id, packet_type) + payload.encode("utf-8") + b"\x00\x00"
        self.sock.sendall(struct.pack("<i", len(body)) + body)
        return packet_id

    def _read(self):
        raw_len = self.sock.recv(4)
        if len(raw_len) < 4:
            return None
        length = struct.unpack("<i", raw_len)[0]
        data = b""
        while len(data) < length:
            chunk = self.sock.recv(length - len(data))
            if not chunk:
                break
            data += chunk
        packet_id, packet_type = struct.unpack("<ii", data[:8])
        payload = data[8:-2].decode("utf-8", errors="replace")
        return packet_id, packet_type, payload

    def command(self, cmd: str) -> str:
        packet_id = self._send(2, cmd)
        # Source RCON may split responses; read until the matching id is seen.
        chunks = []
        while True:
            try:
                response = self._read()
            except socket.timeout:
                break
            if response is None:
                break
            if response[0] == packet_id:
                chunks.append(response[2])
                break
        result = "".join(chunks)
        self.log.append(f"> {cmd}\n{result}")
        return result

    def close(self) -> None:
        try:
            self.sock.close()
        except OSError:
            pass


def connect_with_retry(password: str, deadline: float = 120.0) -> Rcon:
    deadline_at = time.time() + deadline
    while time.time() < deadline_at:
        try:
            return Rcon("127.0.0.1", 25575, password)
        except (OSError, RuntimeError):
            time.sleep(1)
    raise RuntimeError("timed out waiting for RCON")


def main() -> int:
    rcon = connect_with_retry("gravitytest")
    rcon.log = []
    try:
        rcon.command("forceload add 0 0")
        rcon.command("gravityphysicslib status")
        rcon.command("summon minecraft:armor_stand 0 100 0 {NoGravity:1b,Tags:[\"gp_static\"]}")
        time.sleep(0.5)
        rcon.command("data get entity @e[tag=gp_static,limit=1] Pos[1]")
        rcon.command("kill @e[tag=gp_static]")
        rcon.command("execute in minecraft:overworld run summon minecraft:armor_stand 0 200 0 {Tags:[\"gp_fall\"]}")
        time.sleep(0.5)
        rcon.command("data get entity @e[tag=gp_fall,limit=1] Pos[1]")
        time.sleep(1.0)
        rcon.command("data get entity @e[tag=gp_fall,limit=1] Pos[1]")
        time.sleep(1.0)
        rcon.command("data get entity @e[tag=gp_fall,limit=1] Pos[1]")
        rcon.command("gravityphysicslib state @e[tag=gp_fall,limit=1] preset moon")
        time.sleep(1.0)
        rcon.command("data get entity @e[tag=gp_fall,limit=1] Pos[1]")
        rcon.command("gravityphysicslib state @e[tag=gp_fall,limit=1] custom 0.0 5")
        time.sleep(1.0)
        rcon.command("data get entity @e[tag=gp_fall,limit=1] Pos[1]")
        rcon.command("gravityphysicslib state @e[tag=gp_fall,limit=1] clear 5")
        rcon.command("gravityphysicslib state @e[tag=gp_fall,limit=1] clear")
        rcon.command("kill @e[tag=gp_smoke]")
        rcon.command("gravityphysicslib reload")
        rcon.command("save-all flush")
        rcon.command("stop")
    finally:
        Path("tools/rcon_smoke.log").write_text("\n".join(rcon.log) + "\n", encoding="utf-8")
        rcon.close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
