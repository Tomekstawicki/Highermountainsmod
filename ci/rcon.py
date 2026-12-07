#!/usr/bin/env python3
"""Minimalny klient RCON (do testow w CI). Uzycie: rcon.py PORT HASLO komenda [komenda ...]"""
import socket
import struct
import sys


def send(sock, req_id, ptype, body):
    data = struct.pack("<ii", req_id, ptype) + body.encode("utf-8") + b"\x00\x00"
    sock.sendall(struct.pack("<i", len(data)) + data)


def recv(sock):
    raw = b""
    while len(raw) < 4:
        chunk = sock.recv(4 - len(raw))
        if not chunk:
            raise ConnectionError("polaczenie zamkniete")
        raw += chunk
    (length,) = struct.unpack("<i", raw)
    payload = b""
    while len(payload) < length:
        chunk = sock.recv(length - len(payload))
        if not chunk:
            raise ConnectionError("polaczenie zamkniete")
        payload += chunk
    req_id, ptype = struct.unpack("<ii", payload[:8])
    return req_id, ptype, payload[8:-2].decode("utf-8", "replace")


def main():
    port, password, commands = int(sys.argv[1]), sys.argv[2], sys.argv[3:]
    sock = socket.create_connection(("127.0.0.1", port), timeout=120)
    send(sock, 1, 3, password)
    req_id, _, _ = recv(sock)
    if req_id == -1:
        print("RCON: bledne haslo")
        sys.exit(2)
    for i, cmd in enumerate(commands, start=10):
        send(sock, i, 2, cmd)
        _, _, body = recv(sock)
        print(f"> {cmd}\n{body}\n")
    sock.close()


if __name__ == "__main__":
    main()
