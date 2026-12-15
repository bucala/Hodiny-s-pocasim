#!/usr/bin/env python3
"""Vypíše sekciu danej verzie z CHANGELOG.md (poznámky k vydaniu).  Použitie: release_notes.py 1.0.0"""
import re
import sys
from pathlib import Path

version = sys.argv[1]
text = (Path(__file__).resolve().parent.parent / "CHANGELOG.md").read_text(encoding="utf-8")
match = re.search(rf"^## \[{re.escape(version)}\][^\n]*\n(.*?)(?=^## \[|^\[[^\]]+\]: |\Z)", text, re.S | re.M)
if not match:
    sys.exit(f"CHANGELOG.md nemá sekciu [{version}]")
print(match.group(1).strip())
print("\n---\nInštalácia: stiahni `.apk` nižšie a otvor ho v telefóne (povoľ inštaláciu z tohto zdroja).")
