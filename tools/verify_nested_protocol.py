#!/usr/bin/env python3
"""Verify release parents embed one byte-identical, versioned protocol mod."""
import argparse
import hashlib
import io
import json
from zipfile import ZipFile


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
        assert len(matches) == 1, f"{parent}: expected one nested protocol, got {matches}"
        return matches[0]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("bm_jar")
    parser.add_argument("client_jar")
    args = parser.parse_args()
    server = nested_protocol(args.bm_jar)
    client = nested_protocol(args.client_jar)
    assert server == client, f"Nested protocols differ: BM={server}, client={client}"
    assert server[0] == "1.0.0", server
    print(f"Both parents embed protocol {server[0]} sha256={server[1]}")


if __name__ == "__main__":
    main()
