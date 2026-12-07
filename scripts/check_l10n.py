#!/usr/bin/env python3
"""
Validate VetoRing localization files across Android strings, locales_config.xml,
Fastlane store metadata, and multilingual README files.

Uses only the Python 3 standard library.
"""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES_DIR = ROOT / "app" / "src" / "main" / "res"
BASE_STRINGS = RES_DIR / "values" / "strings.xml"
LOCALES_CONFIG = RES_DIR / "xml" / "locales_config.xml"
FASTLANE_DIR = ROOT / "fastlane" / "metadata" / "android"

PLACEHOLDER_RE = re.compile(r"%(?:\d+\$)?[sdfoxegc]")
LINK_RE = re.compile(r'(?:href|src)="([^"]+)"|!?\[[^\]]*\]\(([^)]+)\)')

FASTLANE_LIMITS = {
    "title.txt": 30,
    "short_description.txt": 80,
    "full_description.txt": 4000,
}
CHANGELOG_LIMIT = 500


def android_qualifier_to_bcp47(dir_name: str) -> str:
    """Convert Android resource directory name (e.g. values-es-rES) to BCP-47 (es-ES)."""
    qualifier = dir_name.removeprefix("values-")
    if qualifier.startswith("b+"):
        return qualifier[2:].replace("+", "-")
    return re.sub(r"-r([A-Z]{2})\b", r"-\1", qualifier)


def extract_strings(xml_path: Path) -> tuple[dict[str, str], set[str], dict[str, dict[str, str]]]:
    tree = ET.parse(xml_path)
    root = tree.getroot()
    strings: dict[str, str] = {}
    untranslatable: set[str] = set()
    plurals: dict[str, dict[str, str]] = {}

    for elem in root:
        name = elem.attrib.get("name", "")
        if not name:
            continue
        if elem.attrib.get("translatable") == "false":
            untranslatable.add(name)
            continue
        if elem.tag == "string":
            strings[name] = "".join(elem.itertext())
        elif elem.tag == "plurals":
            plurals[name] = {
                item.attrib.get("quantity", ""): "".join(item.itertext())
                for item in elem
                if item.tag == "item"
            }
    return strings, untranslatable, plurals


def check_placeholders(base_text: str, trans_text: str) -> bool:
    return sorted(PLACEHOLDER_RE.findall(base_text)) == sorted(PLACEHOLDER_RE.findall(trans_text))


def check_android_strings() -> tuple[list[str], list[str]]:
    errors: list[str] = []
    warnings: list[str] = []

    if not BASE_STRINGS.is_file():
        return [f"Missing base strings file: {BASE_STRINGS}"], warnings

    base_strings, untranslatable, base_plurals = extract_strings(BASE_STRINGS)
    total_keys = len(base_strings) + len(base_plurals)

    locale_tags: list[str] = []
    if LOCALES_CONFIG.is_file():
        lc_root = ET.parse(LOCALES_CONFIG).getroot()
        for elem in lc_root:
            if elem.tag == "locale":
                tag = elem.attrib.get("{http://schemas.android.com/apk/res/android}name", "").strip()
                if tag:
                    locale_tags.append(tag)
    else:
        errors.append(f"Missing locales_config.xml: {LOCALES_CONFIG}")

    discovered_bcp47 = {"en"}
    print(f"Base Android strings (en): {len(base_strings)} strings, {len(base_plurals)} plurals ({len(untranslatable)} untranslatable)")

    for strings_file in sorted(RES_DIR.glob("values-*/strings.xml")):
        dir_name = strings_file.parent.name
        bcp47 = android_qualifier_to_bcp47(dir_name)
        discovered_bcp47.add(bcp47)
        try:
            t_strings, _, t_plurals = extract_strings(strings_file)
        except ET.ParseError as exc:
            errors.append(f"{strings_file.relative_to(ROOT)}: XML parse error: {exc}")
            continue

        translated_count = 0
        for key, base_val in base_strings.items():
            if key in t_strings:
                translated_count += 1
                if not check_placeholders(base_val, t_strings[key]):
                    errors.append(
                        f"{strings_file.relative_to(ROOT)}: placeholder mismatch in '{key}': "
                        f"expected {PLACEHOLDER_RE.findall(base_val)}, got {PLACEHOLDER_RE.findall(t_strings[key])}"
                    )
        for key, base_items in base_plurals.items():
            if key in t_plurals:
                translated_count += 1
                expected_ph = sorted(PLACEHOLDER_RE.findall(base_items.get("other", "")))
                for qty, item_val in t_plurals[key].items():
                    if qty != "zero" and sorted(PLACEHOLDER_RE.findall(item_val)) != expected_ph:
                        errors.append(
                            f"{strings_file.relative_to(ROOT)}: plural placeholder mismatch in '{key}[{qty}]'"
                        )

        extra_keys = set(t_strings) - set(base_strings)
        if extra_keys:
            warnings.append(f"{dir_name}: {len(extra_keys)} orphan string key(s): {', '.join(sorted(extra_keys))}")

        pct = (translated_count / total_keys * 100.0) if total_keys else 100.0
        print(f"  - {dir_name} ({bcp47}): {translated_count}/{total_keys} ({pct:.1f}%)")
        if pct >= 80.0 and bcp47 not in locale_tags:
            warnings.append(f"{dir_name} ({bcp47}) has {pct:.1f}% coverage but is missing from locales_config.xml")

    for tag in locale_tags:
        if tag not in discovered_bcp47:
            warnings.append(f"locales_config.xml declares '{tag}' without a matching values-* directory")

    return errors, warnings


def check_fastlane() -> tuple[list[str], list[str]]:
    errors: list[str] = []
    warnings: list[str] = []
    if not FASTLANE_DIR.is_dir():
        return errors, warnings

    print("Fastlane metadata:")
    for locale_dir in sorted(p for p in FASTLANE_DIR.iterdir() if p.is_dir()):
        for fname, limit in FASTLANE_LIMITS.items():
            fpath = locale_dir / fname
            if fpath.is_file():
                length = len(fpath.read_text(encoding="utf-8").strip())
                if length > limit:
                    errors.append(f"{fpath.relative_to(ROOT)}: {length} chars exceeds Play limit ({limit})")
        for changelog in sorted((locale_dir / "changelogs").glob("*.txt")) if (locale_dir / "changelogs").is_dir() else []:
            length = len(changelog.read_text(encoding="utf-8").strip())
            if length > CHANGELOG_LIMIT:
                errors.append(f"{changelog.relative_to(ROOT)}: {length} chars exceeds changelog limit ({CHANGELOG_LIMIT})")
        print(f"  - {locale_dir.name}: OK")
    return errors, warnings


def check_readmes() -> tuple[list[str], list[str]]:
    errors: list[str] = []
    warnings: list[str] = []
    readmes = [ROOT / "README.md", *sorted(ROOT.glob("README.*.md"))]
    print("README files:")
    for readme in readmes:
        if not readme.is_file():
            continue
        text = readme.read_text(encoding="utf-8")
        for m in LINK_RE.finditer(text):
            target = (m.group(1) or m.group(2) or "").strip()
            if not target or target.startswith(("http://", "https://", "mailto:", "#")):
                continue
            target_path = target.split("#", 1)[0]
            resolved = (readme.parent / target_path).resolve()
            if not resolved.exists():
                errors.append(f"{readme.name}: broken local link/image '{target}'")
        print(f"  - {readme.name}: OK")
    return errors, warnings


def main() -> int:
    all_errors: list[str] = []
    all_warnings: list[str] = []

    for check in (check_android_strings, check_fastlane, check_readmes):
        errs, warns = check()
        all_errors.extend(errs)
        all_warnings.extend(warns)

    for warn in all_warnings:
        print(f"WARNING: {warn}")
    for err in all_errors:
        print(f"ERROR: {err}", file=sys.stderr)

    if all_errors:
        return 1
    print("All localization checks passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
