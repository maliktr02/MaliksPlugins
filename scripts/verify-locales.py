#!/usr/bin/env python3
"""Verifies every bundled locale file against its English source of truth.

For each module the script flattens ``messages/en_us.yml`` and every bundled
locale file next to it, then requires:

* the exact same set of keys (no missing, no unknown), and
* the exact same multiset of MiniMessage tags (``<name>``) per key.

Exit code 0 means every module is consistent; 1 lists the offending files.
Run from anywhere: paths are resolved relative to this file's repository.
"""

import pathlib
import re
import sys

import yaml

ROOT = pathlib.Path(__file__).resolve().parent.parent
TAG = re.compile(r"<[a-zA-Z0-9_]+>")
LOCALES = [
    "en_us", "tr_tr", "es_es", "de_de", "pt_br", "ru_ru", "fr_fr", "pl_pl", "zh_cn", "it_it",
    "nl_nl", "uk_ua", "ko_kr", "ja_jp", "id_id", "vi_vn", "cs_cz", "hu_hu", "sv_se", "da_dk",
    "no_no", "fi_fi", "ro_ro", "el_gr", "ar_sa", "fa_ir", "th_th", "hi_in", "bg_bg", "hr_hr",
    "he_il",
]


def flatten(node, prefix=""):
    out = {}
    for key, value in node.items():
        full = f"{prefix}{key}"
        if isinstance(value, dict):
            out.update(flatten(value, full + "."))
        else:
            out[full] = value
    return out


def load(path):
    data = yaml.safe_load(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict):
        raise ValueError(f"{path}: expected a YAML mapping")
    return flatten(data)


def tags(value):
    return sorted(TAG.findall(str(value)))


def check_module(messages):
    problems = []
    base = messages.relative_to(ROOT).parents[3].as_posix()
    english = load(messages / "en_us.yml")
    present = sorted(p.stem for p in messages.glob("*.yml"))
    missing_files = sorted(set(LOCALES) - set(present))
    extra_files = sorted(set(present) - set(LOCALES))
    if missing_files:
        problems.append(f"{base}: missing locale files {missing_files}")
    if extra_files:
        problems.append(f"{base}: unexpected locale files {extra_files}")
    for locale in present:
        if locale == "en_us":
            continue
        values = load(messages / f"{locale}.yml")
        missing = sorted(set(english) - set(values))
        unknown = sorted(set(values) - set(english))
        if missing:
            problems.append(f"{base}/{locale}: missing keys {missing}")
        if unknown:
            problems.append(f"{base}/{locale}: unknown keys {unknown}")
        for key in sorted(set(english) & set(values)):
            if tags(english[key]) != tags(values[key]):
                problems.append(
                    f"{base}/{locale}: tags differ in {key}\n"
                    f"    en_us: {english[key]}\n"
                    f"    {locale}: {values[key]}"
                )
    return problems


def main():
    modules = sorted(
        p.parent
        for p in ROOT.rglob("messages/en_us.yml")
        if "/src/main/resources/" in p.as_posix()
    )
    if not modules:
        print("no modules with messages/en_us.yml found", file=sys.stderr)
        return 1
    problems = []
    for messages in modules:
        problems.extend(check_module(messages))
    if problems:
        print(f"locale verification failed ({len(problems)} problems):", file=sys.stderr)
        for problem in problems:
            print(f"  - {problem}", file=sys.stderr)
        return 1
    print(f"locale verification passed for {len(modules)} modules")
    return 0


if __name__ == "__main__":
    sys.exit(main())
