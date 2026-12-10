#!/usr/bin/env python3
"""Verify release parents embed one byte-identical, versioned protocol mod."""
import argparse
import hashlib
import io
import json
from pathlib import Path
from zipfile import ZipFile


def expected_protocol_version():
    properties = Path(__file__).resolve().parent.parent / "gradle.properties"
    for line in properties.read_text(encoding="utf-8").splitlines():
        stripped = line.strip()
        if stripped.startswith("protocol_version="):
            value = stripped.split("=", 1)[1].strip()
            if value:
                return value
    raise ValueError(f"protocol_version not found in {properties}")


def nested_protocol(parent):
    with ZipFile(parent) as archive:
        metadata = json.loads(archive.read("fabric.mod.json"))
        matches = []
        for entry in metadata.get("jars", []):
            payload = archive.read(entry["file"])
            with ZipFile(io.BytesIO(payload)) as nested:
                child = json.loads(nested.read("fabric.mod.json"))
            if child["id"] == "brainage_combat_protocol":
                matches.append((child["version"], hashlib.sha256(payload).hexdigest()))
        if len(matches) != 1:
            raise ValueError(f"{parent}: expected one nested protocol, got {matches}")
        return matches[0]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("bm_jar")
    parser.add_argument("client_jar")
    args = parser.parse_args()
    expected = expected_protocol_version()
    server = nested_protocol(args.bm_jar)
    client = nested_protocol(args.client_jar)
    if server != client:
        raise ValueError(f"Nested protocols differ: BM={server}, client={client}")
    if server[0] != expected:
        raise ValueError(f"Expected protocol {expected}, got {server}")
    print(f"Both parents embed protocol {server[0]} sha256={server[1]}")


if __name__ == "__main__":
    main()
