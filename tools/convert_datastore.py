#!/usr/bin/env python3
"""Convert an exported AndroidX Preference DataStore to portable Pengeek JSON."""
import argparse
import json
from pathlib import Path
import struct


FORMAT = "pengeek-settings-v1"
MAX_BYTES = 512 * 1024
FEATURE_PREFIXES = ("pref_key_system_", "pref_key_systemui_", "pref_key_controls_",
                    "pref_key_launcher_", "pref_key_various_")


def varint(data, offset):
    result = 0
    for shift in range(0, 70, 7):
        byte = data[offset]
        offset += 1
        result |= (byte & 0x7f) << shift
        if byte < 128:
            return result, offset
    raise ValueError("Invalid protobuf varint")


def fields(data):
    offset = 0
    while offset < len(data):
        tag, offset = varint(data, offset)
        number, wire_type = tag >> 3, tag & 7
        if wire_type == 0:
            payload, offset = varint(data, offset)
        else:
            if wire_type == 2:
                size, offset = varint(data, offset)
            elif wire_type in (1, 5):
                size = 8 if wire_type == 1 else 4
            else:
                raise ValueError("Unsupported protobuf wire type")
            end = offset + size
            if end > len(data):
                raise ValueError("Truncated protobuf message")
            payload = data[offset:end]
            offset = end
        yield number, payload


def convert(data):
    if len(data) > MAX_BYTES:
        raise ValueError("DataStore backup exceeds the size limit")
    preferences = {}
    for field, raw in fields(data):
        if field != 1:
            continue
        entry = dict(fields(raw))
        key = entry[1].decode()
        if not key.startswith(FEATURE_PREFIXES) or key == "pref_key_systemui_restart_time":
            continue
        kind, value = next(iter(fields(entry[2])))
        if kind == 1:
            name, value = "boolean", bool(value)
        elif kind == 2:
            name, value = "float", struct.unpack("<f", value)[0]
        elif kind in (3, 4):
            width = 32 if kind == 3 else 64
            value &= (1 << width) - 1
            if value & (1 << (width - 1)):
                value -= 1 << width
            name = "int" if kind == 3 else "long"
        elif kind == 5:
            name, value = "string", value.decode()
        elif kind == 6:
            name, value = "strings", sorted(item.decode() for tag, item in fields(value) if tag == 1)
        else:
            continue
        preferences[key] = {"type": name, "value": value}
    return {"format": FORMAT, "preferences": preferences}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    with args.source.open("rb") as source:
        content = convert(source.read(MAX_BYTES + 1))
    with args.destination.open("x", encoding="utf-8") as destination:
        json.dump(content, destination, ensure_ascii=False, indent=2, sort_keys=True, allow_nan=False)
        destination.write("\n")


if __name__ == "__main__":
    main()
