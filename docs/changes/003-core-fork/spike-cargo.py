#!/usr/bin/env python3
"""Spike only: make the desktop dependencies optional and add desktop/core features. Edits Cargo.toml in place."""
import re
import sys

path = sys.argv[1]
optional = sys.argv[2].split(",")
text = open(path, encoding="utf-8").read()
lines = text.split("\n")
section = None
out = []
made = []
for line in lines:
    header = re.match(r"^\[(.+)\]\s*$", line)
    if header:
        section = header.group(1)
    m = re.match(r"^([A-Za-z0-9_-]+)\s*=\s*(.+)$", line)
    if m and (section == "dependencies" or (section.startswith("target.") and section.endswith(".dependencies"))) and m.group(1) in optional:
        name, value = m.group(1), m.group(2).strip()
        if value.startswith("{"):
            value = value.rstrip()
            assert value.endswith("}"), line
            value = value[:-1].rstrip() + ", optional = true }"
        else:
            value = "{ version = " + value + ", optional = true }"
        line = f"{name} = {value}"
        made.append(name)
    out.append(line)
text = "\n".join(out)
missing = sorted(set(optional) - set(made))
if missing:
    print("not found in [dependencies]:", missing)
features = "desktop = [" + ", ".join(f'"dep:{n}"' for n in dict.fromkeys(made)) + "]"
text = text.replace("[features]\n", "[features]\ndefault = [\"desktop\"]\n" + features + "\n# The library without desktop UI or integration code, for embedding (Android).\ncore = []\n", 1)
text = text.replace('[[bin]]\nname = "zapfast"\npath = "src/main.rs"', '[[bin]]\nname = "zapfast"\npath = "src/main.rs"\nrequired-features = ["desktop"]', 1)
open(path, "w", encoding="utf-8").write(text)
print("optional:", made)
