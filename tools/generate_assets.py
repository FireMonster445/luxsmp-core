#!/usr/bin/env python3
"""Generates placeholders for every LuxSMP block and item model.

The generated PNGs are intentionally simple 16x16 placeholders. Replace them with
final art using the same paths; no Java changes are needed.
"""
import json
import os
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                    "src", "main", "resources", "assets", "luxsmp")

# name: (base RGB, accent RGB)
BLOCK_TEXTURES = {
    "woodcutter": ((104, 70, 38), (168, 120, 64)),
    "quarry": ((104, 108, 112), (176, 180, 186)),
    "greenhouse": ((52, 112, 60), (118, 196, 122)),
    "mob_collector": ((74, 54, 92), (150, 112, 184)),
    "crate_common": ((140, 112, 76), (206, 178, 132)),
    "crate_rare": ((60, 112, 176), (136, 186, 238)),
    "crate_legendary": ((196, 152, 48), (252, 220, 128)),
}

# These blocks have hand-authored models and must not be replaced by the cube generator.
CUSTOM_BLOCK_MODELS = {"greenhouse"}

ITEM_TEXTURES = {
    "woodcutter": ((126, 86, 46), (196, 148, 84)),
    "quarry": ((124, 128, 134), (208, 212, 218)),
    "greenhouse": ((66, 138, 74), (150, 224, 152)),
    "mob_collector": ((92, 66, 116), (174, 132, 210)),
    "repair_token": ((196, 176, 96), (250, 236, 168)),
    "teleport_token": ((92, 132, 188), (168, 208, 250)),
    "machine_upgrade_token": ((148, 104, 188), (224, 188, 250)),
    "crate_common": ((140, 112, 76), (206, 178, 132)),
    "crate_rare": ((60, 112, 176), (136, 186, 238)),
    "crate_legendary": ((196, 152, 48), (252, 220, 128)),
}


def png(path, base, accent):
    """Writes a 16x16 PNG with a light border, accent corner and a simple pattern."""
    rows = []
    for y in range(16):
        row = bytearray()
        for x in range(16):
            border = x in (0, 15) or y in (0, 15)
            corner = (x < 3 and y < 3) or (x > 12 and y > 12)
            stripe = (x + y) % 8 in (0, 1)
            if border:
                pixel = tuple(max(0, c - 40) for c in base)
            elif corner:
                pixel = accent
            elif stripe:
                pixel = tuple(min(255, c + 18) for c in base)
            else:
                pixel = base
            row.extend(pixel)
            row.append(255)
        rows.append(bytes(row))
    raw = b"".join(b"\x00" + r for r in rows)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9))
    data += chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as handle:
        handle.write(data)


def write_json(path, payload):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(payload, handle, indent=2)
        handle.write("\n")


def main():
    generated_blocks = 0
    for name, (base, accent) in BLOCK_TEXTURES.items():
        if name in CUSTOM_BLOCK_MODELS:
            continue
        png(os.path.join(ROOT, "textures", "block", name + ".png"), base, accent)
        write_json(os.path.join(ROOT, "models", "block", name + ".json"), {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": "luxsmp:block/" + name},
        })
        generated_blocks += 1
    for name, (base, accent) in ITEM_TEXTURES.items():
        png(os.path.join(ROOT, "textures", "item", name + ".png"), base, accent)
        write_json(os.path.join(ROOT, "models", "item", name + ".json"), {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "luxsmp:item/" + name},
        })
    print("Generated", generated_blocks, "block and", len(ITEM_TEXTURES), "item assets in", ROOT)


if __name__ == "__main__":
    main()
