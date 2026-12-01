#!/usr/bin/env python3
"""Build the checked-in isotope authority snapshot without network access.

The source hierarchy is deliberate:

* NUBASE2020 decides which ground states are stable.
* IAEA NuDat is preferred for atomic masses and numeric half-lives.
* NUBASE2020 supplies a measured-mass fallback and a half-life fallback when
  IAEA has no usable value.
* Ground-state identities start with every IAEA NuDat ground state. K-32 is
  explicitly restored from NUBASE2020 because IAEA omits it. This yields the
  reviewed 3384-ground-state inventory.
* U-239n is the only isomer admitted by this release. Its mass is intentionally
  null because the NUBASE mass excess is a systematic estimate.

The input hashes are pinned. No URL is fetched by this script.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import math
import re
from collections import Counter
from pathlib import Path
from typing import Any


SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_STABLE_CSV = SCRIPT_DIR / "data" / "nubase2020_stable_ground_states.csv"
DEFAULT_OUTPUT = SCRIPT_DIR / "data" / "nuclide_reference_authority.json"

EXPECTED_NUBASE_SHA256 = (
    "1585a5eea86c5e17e90307c7e6e786d060049c4039e392a261ff6db977df9859"
)
EXPECTED_STABLE_SHA256 = (
    "34bd6a5bcc97704642b61c3c318d73d4614731446b4851f54c750b92420981a0"
)
EXPECTED_IAEA_SHA256 = (
    "8aee5dc431af1e35fcb49746387b83e927b3c300e7787defbda621a08212c795"
)

EXPECTED_NUBASE_GROUND_ROWS = 3557
EXPECTED_NUBASE_STATE_ROWS = 5842
EXPECTED_NUBASE_KNOWN_MASS_ROWS = 2549
EXPECTED_NUBASE_STABLE_ROWS = 253
EXPECTED_IAEA_ALL_ROWS = 3386
EXPECTED_IAEA_NEUTRON_ROWS = 3
EXPECTED_IAEA_GROUND_ROWS = 3383
EXPECTED_IAEA_STABLE_ROWS = 244
EXPECTED_GROUND_ROWS = 3384
EXPECTED_ISOMER_ROWS = 1
EXPECTED_TOTAL_ROWS = 3385
EXPECTED_STABLE_ROWS = 253

ATOMIC_MASS_UNIT_KEV = 931_494.10242
MAX_ABS_MASS_DEFECT = 0.35

UNIT_MAP = {
    "y": (1.0, "year", "年"),
    "Y": (1.0, "year", "年"),
    "ky": (1e3, "year", "年"),
    "My": (1e6, "year", "年"),
    "Gy": (1e9, "year", "年"),
    "Ty": (1e12, "year", "年"),
    "Py": (1e15, "year", "年"),
    "Ey": (1e18, "year", "年"),
    "Zy": (1e21, "year", "年"),
    "Yy": (1e24, "year", "年"),
    "d": (1.0, "day", "天"),
    "h": (1.0, "hour", "小时"),
    "m": (1.0, "minute", "分钟"),
    "s": (1.0, "second", "秒"),
    "ms": (1.0, "millisecond", "毫秒"),
    "us": (1.0, "microsecond", "微秒"),
    "ns": (1.0, "nanosecond", "纳秒"),
    "ps": (1.0, "picosecond", "皮秒"),
    "as": (1.0, "attosecond", "阿秒"),
    "zs": (1.0, "zeptosecond", "仄秒"),
    "ys": (1.0, "yoctosecond", "幺秒"),
}

FALLBACK_UNITS = (
    (31_557_600.0, "year", "年"),
    (86_400.0, "day", "天"),
    (3_600.0, "hour", "小时"),
    (60.0, "minute", "分钟"),
    (1.0, "second", "秒"),
    (1e-3, "millisecond", "毫秒"),
    (1e-6, "microsecond", "微秒"),
    (1e-9, "nanosecond", "纳秒"),
    (1e-12, "picosecond", "皮秒"),
    (1e-18, "attosecond", "阿秒"),
    (1e-21, "zeptosecond", "仄秒"),
    (1e-24, "yoctosecond", "幺秒"),
)

ALLOWED_PERIOD_UNITS = {
    "year",
    "day",
    "hour",
    "minute",
    "second",
    "millisecond",
    "microsecond",
    "nanosecond",
    "picosecond",
    "attosecond",
    "zeptosecond",
    "yoctosecond",
    "stable",
    "unknown",
}

IAEA_QUALIFIERS = {
    "": None,
    "LT": "<",
    "GT": ">",
    "GE": ">=",
    "AP": "~",
}
ALLOWED_QUALIFIERS = {None, "<", ">", ">=", "~"}

REVIEWED_STABILITY = {
    (19, 32): False,
    (30, 54): False,
    (38, 89): False,
    (41, 92): False,
    (41, 94): False,
    (49, 127): False,
    (76, 184): False,
    (49, 113): True,
    (52, 120): True,
    (53, 127): True,
}

AUTHORITY_POLICY = {
    "stable": "NUBASE2020 half-life field equal to stbl is decisive",
    "mass": (
        "use IAEA atomic_mass first; otherwise use NUBASE2020 mass excess "
        "only when it is not marked with #"
    ),
    "halfLife": (
        "use numeric IAEA half_life and unit first; otherwise use NUBASE2020 "
        "half-life and unit; unknown values stay null/unknown"
    ),
    "iaeaStableConflict": (
        "IAEA STABLE is treated as non-stable when NUBASE2020 is not stbl; "
        "a usable NUBASE half-life is retained as fallback"
    ),
    "nubaseStable": (
        "NUBASE2020 stable rows always emit period=null and periodUnit=stable, "
        "even if IAEA contains a numeric half-life"
    ),
    "identity": (
        "all IAEA NuDat ground states plus the explicit NUBASE-only K-32 row"
    ),
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise RuntimeError(message)


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def require_hash(path: Path, expected: str, label: str) -> str:
    actual = sha256_file(path)
    require(
        actual.lower() == expected,
        f"{label} SHA-256 mismatch: expected {expected}, got {actual}",
    )
    return actual


def canonical_json(value: Any) -> str:
    return json.dumps(value, ensure_ascii=False, indent=2, sort_keys=False) + "\n"


def write_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def parse_float(value: Any) -> float | None:
    if value is None:
        return None
    text = str(value).strip()
    if not text:
        return None
    try:
        number = float(text)
    except ValueError:
        return None
    return number if math.isfinite(number) else None


def parse_nubase_number(value: str) -> tuple[float | None, bool]:
    text = value.strip()
    if not text:
        return None, False
    systematic = text.endswith("#")
    if systematic:
        text = text[:-1]
    return parse_float(text), systematic


def parse_nubase_half_life(value: str) -> tuple[float | None, str | None, bool]:
    text = value.strip()
    if not text or text in {"stbl", "p-unst"}:
        return None, None, False
    match = re.fullmatch(r"(<=|>=|<|>|~)?\s*(.+?)(#)?", text)
    if match is None:
        raise RuntimeError(f"unsupported NUBASE half-life syntax: {text!r}")
    qualifier = match.group(1)
    systematic = match.group(3) == "#"
    number = parse_float(match.group(2))
    require(
        qualifier != "<=",
        f"unsupported NUBASE half-life qualifier: {text!r}",
    )
    require(
        qualifier in ALLOWED_QUALIFIERS,
        f"unsupported NUBASE half-life qualifier: {text!r}",
    )
    require(number is not None and number > 0.0, f"invalid NUBASE half-life: {text!r}")
    return number, qualifier, systematic


def convert_unit(
    number: float,
    unit_code: str,
) -> tuple[float, str, str] | None:
    unit = UNIT_MAP.get(unit_code)
    if unit is None:
        return None
    factor, code, label = unit
    return number * factor, code, label


def choose_fallback_unit(seconds: float) -> tuple[float, str, str]:
    for factor, code, label in FALLBACK_UNITS:
        if seconds >= factor:
            return seconds / factor, code, label
    factor, code, label = FALLBACK_UNITS[-1]
    return seconds / factor, code, label


def blank_half_life() -> dict[str, Any]:
    return {
        "period": None,
        "periodUnit": "unknown",
        "periodUnitLabel": "未知",
        "periodQualifier": None,
        "periodSource": "unavailable",
    }


def parse_iaea_half_life(record: dict[str, str]) -> dict[str, Any]:
    raw_value = record["half_life"].strip()
    if not raw_value:
        return blank_half_life()

    operator = record["operator_hl"].strip().upper()
    require(operator in IAEA_QUALIFIERS, f"unknown IAEA operator: {operator!r}")
    qualifier = IAEA_QUALIFIERS[operator]
    unit_code = record["unit_hl"].strip()
    number = parse_float(raw_value)

    if unit_code in {"eV", "keV", "MeV"}:
        seconds = parse_float(record["half_life_sec"])
        if seconds is None or seconds <= 0.0:
            return blank_half_life()
        period, period_unit, period_label = choose_fallback_unit(seconds)
        source = "IAEA NuDat (half_life_sec for energy unit)"
    else:
        converted = convert_unit(number, unit_code) if number is not None else None
        if converted is None:
            return blank_half_life()
        period, period_unit, period_label = converted
        source = "IAEA NuDat"

    require(period > 0.0, f"non-positive IAEA half-life: {record}")
    require(
        period_unit in ALLOWED_PERIOD_UNITS - {"stable", "unknown"},
        f"unsupported converted IAEA unit: {period_unit}",
    )
    return {
        "period": period,
        "periodUnit": period_unit,
        "periodUnitLabel": period_label,
        "periodQualifier": qualifier,
        "periodSource": source,
    }


def parse_nubase_half_life_fields(
    value: str,
    unit_code: str,
) -> dict[str, Any]:
    number, qualifier, systematic = parse_nubase_half_life(value)
    if number is None:
        return blank_half_life()
    converted = convert_unit(number, unit_code)
    if converted is None:
        return blank_half_life()
    period, period_unit, period_label = converted
    return {
        "period": period,
        "periodUnit": period_unit,
        "periodUnitLabel": period_label,
        "periodQualifier": qualifier,
        "periodSource": (
            "NUBASE2020 (systematic half-life)"
            if systematic
            else "NUBASE2020"
        ),
    }


def nubase_mass_from_excess(
    mass_number: int,
    mass_excess: float,
) -> float:
    return mass_number + mass_excess / ATOMIC_MASS_UNIT_KEV


def mass_is_parser_compatible(mass: float | None, mass_number: int) -> bool:
    return (
        mass is not None
        and math.isfinite(mass)
        and 0.0 < mass < 400.0
        and abs(mass - mass_number) <= MAX_ABS_MASS_DEFECT
    )


def parse_stable_csv(
    path: Path,
    raw_nubase_lines: set[str],
) -> tuple[set[tuple[int, int]], list[dict[str, str]]]:
    with path.open("r", encoding="utf-8-sig", newline="") as handle:
        rows = list(csv.DictReader(handle))

    require(
        len(rows) == EXPECTED_NUBASE_STABLE_ROWS,
        f"expected {EXPECTED_NUBASE_STABLE_ROWS} stable CSV rows, got {len(rows)}",
    )
    keys: set[tuple[int, int]] = set()
    for row in rows:
        require(row["source_edition"] == "nubase2020", f"unexpected stable edition: {row}")
        z = int(row["z"])
        mass_number = int(row["a"])
        key = (z, mass_number)
        require(key not in keys, f"duplicate stable CSV key: {key}")
        require(row["half_life_code"] == "stbl", f"non-stable row in stable CSV: {row}")
        require(row["source_row"] in raw_nubase_lines, f"stable source row missing: {row}")
        keys.add(key)
    return keys, rows


def parse_nubase(
    path: Path,
) -> tuple[
    dict[tuple[int, int], dict[str, Any]],
    dict[tuple[int, int, int, str], dict[str, Any]],
    dict[str, Any],
    set[str],
]:
    ground: dict[tuple[int, int], dict[str, Any]] = {}
    all_states: dict[tuple[int, int, int, str], dict[str, Any]] = {}
    raw_lines: set[str] = set()
    source_line_count = 0

    with path.open("r", encoding="utf-8", newline="") as handle:
        for line_number, line in enumerate(handle, start=1):
            raw = line.rstrip("\r\n")
            if raw.startswith("#") or len(raw) < 17:
                continue
            try:
                mass_number = int(raw[0:3])
                zi = int(raw[4:8])
            except ValueError:
                continue

            z = zi // 10
            state_index = zi % 10
            state_suffix = raw[16:17].strip()
            name_field = raw[11:16].strip()
            match = re.fullmatch(r"(\d+)([A-Za-z]{1,2})", name_field)
            require(match is not None, f"invalid NUBASE name field at line {line_number}")
            require(
                int(match.group(1)) == mass_number,
                f"NUBASE mass-number mismatch at line {line_number}",
            )
            symbol = match.group(2)
            if not (1 <= z <= 118):
                continue

            source_line_count += 1
            raw_lines.add(raw)
            mass_excess, systematic_mass = parse_nubase_number(raw[18:31])
            nubase_mass = (
                nubase_mass_from_excess(mass_number, mass_excess)
                if mass_excess is not None and not systematic_mass
                else None
            )
            record = {
                "z": z,
                "a": mass_number,
                "symbol": symbol,
                "stateIndex": state_index,
                "stateSuffix": state_suffix,
                "massExcess": mass_excess,
                "systematicMass": systematic_mass,
                "mass": nubase_mass,
                "halfLifeRaw": raw[69:78].strip(),
                "halfLifeUnitRaw": raw[78:80].strip(),
                "spin": raw[88:102].strip(),
                "sourceLine": line_number,
                "raw": raw,
            }
            identity = (z, mass_number, state_index, state_suffix)
            require(identity not in all_states, f"duplicate NUBASE state: {identity}")
            all_states[identity] = record

            if state_index == 0 and not state_suffix:
                key = (z, mass_number)
                require(key not in ground, f"duplicate NUBASE ground state: {key}")
                record["stable"] = record["halfLifeRaw"] == "stbl"
                record["halfLife"] = (
                    blank_half_life()
                    if record["stable"]
                    else parse_nubase_half_life_fields(
                        record["halfLifeRaw"],
                        record["halfLifeUnitRaw"],
                    )
                )
                ground[key] = record

    require(
        source_line_count == EXPECTED_NUBASE_STATE_ROWS,
        f"expected {EXPECTED_NUBASE_STATE_ROWS} NUBASE state rows, got {source_line_count}",
    )
    require(
        len(ground) == EXPECTED_NUBASE_GROUND_ROWS,
        f"expected {EXPECTED_NUBASE_GROUND_ROWS} NUBASE ground keys, got {len(ground)}",
    )
    stable_count = sum(1 for row in ground.values() if row["stable"])
    known_mass_count = sum(1 for row in ground.values() if row["mass"] is not None)
    require(
        stable_count == EXPECTED_NUBASE_STABLE_ROWS,
        f"expected {EXPECTED_NUBASE_STABLE_ROWS} NUBASE stable rows, got {stable_count}",
    )
    require(
        known_mass_count == EXPECTED_NUBASE_KNOWN_MASS_ROWS,
        f"expected {EXPECTED_NUBASE_KNOWN_MASS_ROWS} non-systematic NUBASE masses, "
        f"got {known_mass_count}",
    )

    u239n = all_states.get((92, 239, 2, "n"))
    require(u239n is not None, "NUBASE2020 U-239n row is missing")
    require(u239n["systematicMass"], "expected U-239n NUBASE mass to be systematic")

    metadata = {
        "groundRowCount": len(ground),
        "stableRowCount": stable_count,
        "knownMassRowCount": known_mass_count,
        "systematicMassRowCount": len(ground) - known_mass_count,
        "u239nSourceLine": u239n["sourceLine"],
    }
    return ground, all_states, metadata, raw_lines


def parse_iaea(path: Path) -> tuple[dict[tuple[int, int], dict[str, Any]], dict[str, Any]]:
    with path.open("r", encoding="utf-8-sig", newline="") as handle:
        records = list(csv.DictReader(handle))
    require(
        len(records) == EXPECTED_IAEA_ALL_ROWS,
        f"expected {EXPECTED_IAEA_ALL_ROWS} IAEA rows, got {len(records)}",
    )

    rows: dict[tuple[int, int], dict[str, Any]] = {}
    neutron_rows = 0
    for record in records:
        z = int(record["z"])
        neutrons = int(record["n"])
        if z == 0:
            neutron_rows += 1
            continue
        require(1 <= z <= 118 and neutrons >= 0, f"invalid IAEA identity: {record}")
        mass_number = z + neutrons
        key = (z, mass_number)
        require(key not in rows, f"duplicate IAEA ground state: {key}")
        symbol = record["symbol"].strip()
        require(symbol, f"empty IAEA symbol: {record}")
        mass_micro_u = parse_float(record["atomic_mass"])
        mass = mass_micro_u / 1_000_000.0 if mass_micro_u is not None else None
        stable_marker = record["half_life"].strip().upper() == "STABLE"
        half_life = blank_half_life() if stable_marker else parse_iaea_half_life(record)
        rows[key] = {
            "z": z,
            "a": mass_number,
            "symbol": symbol,
            "mass": mass,
            "stableMarker": stable_marker,
            "halfLife": half_life,
            "spin": record["jp"].strip(),
        }

    require(
        neutron_rows == EXPECTED_IAEA_NEUTRON_ROWS,
        f"expected {EXPECTED_IAEA_NEUTRON_ROWS} IAEA neutron rows, got {neutron_rows}",
    )
    require(
        len(rows) == EXPECTED_IAEA_GROUND_ROWS,
        f"expected {EXPECTED_IAEA_GROUND_ROWS} IAEA ground rows, got {len(rows)}",
    )
    stable_count = sum(1 for row in rows.values() if row["stableMarker"])
    require(
        stable_count == EXPECTED_IAEA_STABLE_ROWS,
        f"expected {EXPECTED_IAEA_STABLE_ROWS} IAEA stable rows, got {stable_count}",
    )

    metadata = {
        "allRowCount": len(records),
        "neutronRowCount": neutron_rows,
        "groundRowCount": len(rows),
        "stableRowCount": stable_count,
        "missingMassRowCount": sum(1 for row in rows.values() if row["mass"] is None),
    }
    return rows, metadata


def stable_half_life() -> dict[str, Any]:
    return {
        "period": None,
        "periodUnit": "stable",
        "periodUnitLabel": "稳定",
        "periodQualifier": None,
        "periodSource": "NUBASE2020",
    }


def choose_half_life(
    iaea: dict[str, Any] | None,
    nubase: dict[str, Any] | None,
) -> dict[str, Any]:
    if iaea is not None and not iaea["stableMarker"]:
        candidate = iaea["halfLife"]
        if candidate["period"] is not None:
            return dict(candidate)
    if nubase is not None:
        candidate = nubase["halfLife"]
        if candidate["period"] is not None:
            return dict(candidate)
    return blank_half_life()


def validate_output_row(row: dict[str, Any]) -> None:
    require(1 <= row["elementNumber"] <= 118, f"invalid output element number: {row}")
    require(bool(row["symbol"]), f"empty output symbol: {row}")
    require(re.match(r"^\d+[a-z]?$", row["nucleid"]) is not None, f"invalid nucleid: {row}")
    require(row["periodUnit"] in ALLOWED_PERIOD_UNITS, f"invalid period unit: {row}")
    require(row["periodQualifier"] in ALLOWED_QUALIFIERS, f"invalid qualifier: {row}")
    require(
        (row["periodUnit"] == "stable") == row["stable"],
        f"stable/unit mismatch: {row}",
    )
    require(not row["stable"] or row["mass"] is not None, f"stable row lacks mass: {row}")
    require(
        not row["stable"]
        or (row["period"] is None and row["periodQualifier"] is None),
        f"stable row has a half-life: {row}",
    )
    require(
        row["periodQualifier"] is None or row["period"] is not None,
        f"qualifier without half-life: {row}",
    )
    require(
        row["stable"]
        or row["periodUnit"] == "unknown"
        or row["period"] is not None,
        f"non-stable row has a known unit but no value: {row}",
    )
    require(
        row["periodUnit"] != "unknown"
        or (row["period"] is None and row["periodQualifier"] is None),
        f"unknown half-life unit has a value or qualifier: {row}",
    )
    require(
        row["mass"] is None
        or mass_is_parser_compatible(row["mass"], row["massNumber"]),
        f"parser-incompatible mass: {row}",
    )
    require(
        row["period"] is None or (math.isfinite(row["period"]) and row["period"] > 0.0),
        f"invalid half-life: {row}",
    )


def build_reference(
    nubase_path: Path,
    stable_path: Path,
    iaea_path: Path,
) -> dict[str, Any]:
    nubase_sha = require_hash(
        nubase_path,
        EXPECTED_NUBASE_SHA256,
        "NUBASE2020",
    )
    stable_sha = require_hash(
        stable_path,
        EXPECTED_STABLE_SHA256,
        "NUBASE2020 stable ground-state CSV",
    )
    iaea_sha = require_hash(iaea_path, EXPECTED_IAEA_SHA256, "IAEA NuDat")

    nubase, all_nubase_states, nubase_stats, raw_lines = parse_nubase(nubase_path)
    stable_keys, _ = parse_stable_csv(stable_path, raw_lines)
    iaea, iaea_stats = parse_iaea(iaea_path)

    nubase_stable_keys = {
        key for key, row in nubase.items() if row["stable"]
    }
    require(
        stable_keys == nubase_stable_keys,
        "stable CSV does not exactly match NUBASE stbl ground states",
    )

    ground_keys = set(iaea) | {(19, 32)}
    require(
        len(ground_keys) == EXPECTED_GROUND_ROWS,
        f"expected {EXPECTED_GROUND_ROWS} ground identities, got {len(ground_keys)}",
    )
    require(
        (19, 32) in nubase,
        "K-32 NUBASE-only ground row is missing",
    )

    output_rows: list[dict[str, Any]] = []
    iaea_stable_overridden: list[str] = []
    nubase_stable_added: list[str] = []
    iaea_invalid_mass_replaced: list[str] = []

    for key in sorted(ground_keys):
        z, mass_number = key
        iaea_row = iaea.get(key)
        nubase_row = nubase.get(key)
        symbol = (
            iaea_row["symbol"]
            if iaea_row is not None
            else nubase_row["symbol"] if nubase_row is not None else ""
        )
        if iaea_row is not None and nubase_row is not None:
            require(
                iaea_row["symbol"] == nubase_row["symbol"],
                f"symbol mismatch for {symbol}-{mass_number}",
            )

        mass: float | None = None
        mass_source = "unavailable"
        if iaea_row is not None and mass_is_parser_compatible(
            iaea_row["mass"],
            mass_number,
        ):
            mass = iaea_row["mass"]
            mass_source = "IAEA NuDat"
        elif (
            nubase_row is not None
            and mass_is_parser_compatible(nubase_row["mass"], mass_number)
        ):
            mass = nubase_row["mass"]
            mass_source = "NUBASE2020"
            if iaea_row is not None and iaea_row["mass"] is not None:
                iaea_invalid_mass_replaced.append(f"{symbol}-{mass_number}")

        stable = key in stable_keys
        half_life = (
            stable_half_life()
            if stable
            else choose_half_life(iaea_row, nubase_row)
        )
        if iaea_row is not None and iaea_row["stableMarker"] and not stable:
            iaea_stable_overridden.append(f"{symbol}-{mass_number}")
        if stable and (iaea_row is None or not iaea_row["stableMarker"]):
            nubase_stable_added.append(f"{symbol}-{mass_number}")

        spin = ""
        if iaea_row is not None and iaea_row["spin"]:
            spin = iaea_row["spin"]
        elif nubase_row is not None:
            spin = nubase_row["spin"]

        row = {
            "elementNumber": z,
            "symbol": symbol,
            "nucleid": str(mass_number),
            "massNumber": mass_number,
            "state": "ground",
            "mass": mass,
            "period": half_life["period"],
            "periodUnit": half_life["periodUnit"],
            "periodUnitLabel": half_life["periodUnitLabel"],
            "periodQualifier": half_life["periodQualifier"],
            "stable": stable,
            "spin": spin,
            "massSource": mass_source,
            "periodSource": half_life["periodSource"],
        }
        validate_output_row(row)
        output_rows.append(row)

    u239n_source = all_nubase_states.get((92, 239, 2, "n"))
    require(u239n_source is not None, "U-239n disappeared after NUBASE parsing")
    u239n_half_life = parse_nubase_half_life_fields(
        u239n_source["halfLifeRaw"],
        u239n_source["halfLifeUnitRaw"],
    )
    u239n = {
        "elementNumber": 92,
        "symbol": "U",
        "nucleid": "239n",
        "massNumber": 239,
        "state": "isomer-n",
        "mass": None,
        "period": u239n_half_life["period"],
        "periodUnit": u239n_half_life["periodUnit"],
        "periodUnitLabel": u239n_half_life["periodUnitLabel"],
        "periodQualifier": u239n_half_life["periodQualifier"],
        "stable": False,
        "spin": u239n_source["spin"],
        "massSource": "unavailable",
        "periodSource": u239n_half_life["periodSource"],
    }
    validate_output_row(u239n)
    require(u239n["mass"] is None, "U-239n mass must remain null")
    require(not u239n["stable"], "U-239n must not be stable")
    output_rows.append(u239n)

    output_rows.sort(
        key=lambda row: (
            row["elementNumber"],
            row["massNumber"],
            row["nucleid"],
            row["symbol"],
        )
    )
    require(
        len(output_rows) == EXPECTED_TOTAL_ROWS,
        f"expected {EXPECTED_TOTAL_ROWS} total rows, got {len(output_rows)}",
    )
    require(
        sum(1 for row in output_rows if row["state"] == "ground")
        == EXPECTED_GROUND_ROWS,
        "ground-state row count mismatch",
    )
    require(
        sum(1 for row in output_rows if row["nucleid"] == "239n")
        == EXPECTED_ISOMER_ROWS,
        "isomer row count mismatch",
    )
    stable_count = sum(1 for row in output_rows if row["stable"])
    require(
        stable_count == EXPECTED_STABLE_ROWS,
        f"expected {EXPECTED_STABLE_ROWS} stable rows, got {stable_count}",
    )
    require(
        {row["elementNumber"] for row in output_rows if row["state"] == "ground"}
        == set(range(1, 119)),
        "not every element 1..118 has a ground-state row",
    )

    key_index = {
        (row["elementNumber"], row["nucleid"]): row
        for row in output_rows
    }
    for key, expected_stable in REVIEWED_STABILITY.items():
        row = key_index[(key[0], str(key[1]))]
        require(
            row["stable"] is expected_stable,
            f"reviewed stability mismatch for {row['symbol']}-{key[1]}",
        )
    require(not key_index[(92, "239n")]["stable"], "U-239n must be non-stable")
    require(key_index[(92, "239n")]["mass"] is None, "U-239n mass must be null")

    mass_source_counts = Counter(row["massSource"] for row in output_rows)
    period_source_counts = Counter(row["periodSource"] for row in output_rows)
    period_unit_counts = Counter(row["periodUnit"] for row in output_rows)
    statistics = {
        "groundCount": EXPECTED_GROUND_ROWS,
        "isomerCount": EXPECTED_ISOMER_ROWS,
        "totalCount": len(output_rows),
        "stableCount": stable_count,
        "missingMassCount": sum(1 for row in output_rows if row["mass"] is None),
        "unknownHalfLifeCount": sum(
            1 for row in output_rows if row["periodUnit"] == "unknown"
        ),
        "qualifiedHalfLifeCount": sum(
            1 for row in output_rows if row["periodQualifier"] is not None
        ),
        "massSourceCounts": dict(sorted(mass_source_counts.items())),
        "periodSourceCounts": dict(sorted(period_source_counts.items())),
        "periodUnitCounts": dict(sorted(period_unit_counts.items())),
    }

    reference = {
        "schemaVersion": 2,
        "generatedDate": "2026-11-29",
        "authorityPolicy": AUTHORITY_POLICY,
        "sources": {
            "nubase2020": {
                "name": "NUBASE2020 nuclear-properties evaluation",
                "file": nubase_path.name,
                "sha256": nubase_sha,
                "citation": (
                    "F. G. Kondev, M. Wang, W. J. Huang, S. Naimi, G. Audi, "
                    "Chin. Phys. C 45, 030001 (2021)"
                ),
                "doi": "10.1088/1674-1137/abddae",
                "license": "Creative Commons Attribution 3.0 (CC BY 3.0)",
                "usage": (
                    "decisive stable set and state, mass-excess fallback, "
                    "half-life fallback, spin fallback"
                ),
            },
            "nubase2020StableGroundStates": {
                "name": "NUBASE2020 stable ground-state extract",
                "file": stable_path.name,
                "sha256": stable_sha,
                "derivation": "ground-state rows whose NUBASE half-life field is stbl",
                "license": "inherits NUBASE2020 attribution terms; generated extract",
            },
            "iaeaNuDat": {
                "name": "IAEA Nuclear Data Services / NuDat ground states",
                "file": iaea_path.name,
                "sha256": iaea_sha,
                "retrievedAt": "2026-11-29",
                "usage": "preferred atomic masses and numeric half-lives",
                "license": (
                    "No per-record redistribution license was present in the "
                    "snapshot; verify current IAEA terms before redistribution"
                ),
            },
        },
        "selection": {
            "nubaseGroundRows": nubase_stats["groundRowCount"],
            "nubaseKnownMassGroundRows": nubase_stats["knownMassRowCount"],
            "nubaseSystematicMassExcludedRows": nubase_stats[
                "systematicMassRowCount"
            ],
            "iaeaAllRows": iaea_stats["allRowCount"],
            "iaeaNeutronRowsExcluded": iaea_stats["neutronRowCount"],
            "iaeaGroundRows": iaea_stats["groundRowCount"],
            "iaeaStableRowsBeforeNubaseOverride": iaea_stats["stableRowCount"],
            "nubaseOnlyRetainedIdentities": ["K-32"],
            "nubaseOnlyKnownMassExcludedForReviewedCount": ["Li-13"],
            "isomers": ["U-239n"],
            "groundIdentityRule": AUTHORITY_POLICY["identity"],
        },
        "reconciliation": {
            "iaeaStableOverriddenByNubase": iaea_stable_overridden,
            "nubaseStableAddedVersusIaea": nubase_stable_added,
            "iaeaInvalidMassReplacedByNubase": iaea_invalid_mass_replaced,
        },
        "statistics": statistics,
        "nuclides": output_rows,
    }

    require(
        reference["statistics"]["stableCount"] == EXPECTED_STABLE_ROWS,
        "final stable count mismatch",
    )
    return reference


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--nubase",
        type=Path,
        required=True,
        help="local NUBASE2020 nubase_4.mas20 file",
    )
    parser.add_argument(
        "--stable",
        type=Path,
        default=DEFAULT_STABLE_CSV,
        help="checked-in NUBASE2020 stable ground-state CSV",
    )
    parser.add_argument(
        "--iaea",
        type=Path,
        required=True,
        help="local IAEA NuDat ground-state CSV",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
    )
    args = parser.parse_args()

    reference = build_reference(
        args.nubase.resolve(),
        args.stable.resolve(),
        args.iaea.resolve(),
    )
    output = args.output.resolve()
    write_text(output, canonical_json(reference))
    print(f"ground={reference['statistics']['groundCount']}")
    print(f"isomers={reference['statistics']['isomerCount']}")
    print(f"total={reference['statistics']['totalCount']}")
    print(f"stable={reference['statistics']['stableCount']}")
    print(f"missing_mass={reference['statistics']['missingMassCount']}")
    print(f"reference_sha256={sha256_file(output)}")
    print(f"output={output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
