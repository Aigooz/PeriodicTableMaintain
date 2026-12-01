#!/usr/bin/env python3
"""Build the offline extended element-property asset.

The generated asset supplements ``elements_properties.json`` without changing
the existing JSON or application code. It combines:

* Taha Ahmed, "Properties of the elements" (CC BY 4.0), archived at a pinned
  public GitHub commit after the original Figshare DOI became unavailable from
  this build environment.
* Periodic-Table-JSON by Bowserinator and contributors (CC BY-SA 3.0), pinned
  for appearance strings.
* PubChem PUG REST exact-name CID lookup (PubChem Terms of Use).
* Mendeleev's open element database (MIT), including source-reported discoverer
  strings and supplemented by its cited CRC and Wikipedia-derived fields.
* NIST Atomic Spectra Database neutral-atom observed visible lines.

The script is network-enabled; the Android asset it writes is fully offline.
Use ``--force-download`` to refresh the temporary upstream cache.
"""

from __future__ import annotations

import argparse
import concurrent.futures
import csv
import hashlib
import html
import io
import json
import math
import os
import re
import sqlite3
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import date
from html.parser import HTMLParser
from pathlib import Path
from typing import Any


PROJECT_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUTPUT = (
    PROJECT_ROOT / "app/src/main/assets/elements_extended_properties.json"
)
DEFAULT_CACHE = (
    Path(tempfile.gettempdir()) / "PeriodicTableMaintain-property-sources"
)

TAHA_COMMIT = "7a5bde3f0227a6eed341d99788eb2decfdcde320"
TAHA_CSV_URL = (
    "https://raw.githubusercontent.com/keegandonley/hypothesis/"
    f"{TAHA_COMMIT}/scripts/datasets/sources/periodic_table.csv"
)
TAHA_DOI_URL = "https://doi.org/10.6084/m9.figshare.1295585.v1"
TAHA_LICENSE_URL = "https://creativecommons.org/licenses/by/4.0/"
BOWSER_REVISION = "a4859536499c2cb7ddf2666d8273e4ec98084d0a"
BOWSER_JSON_URL = (
    "https://raw.githubusercontent.com/Bowserinator/Periodic-Table-JSON/"
    f"{BOWSER_REVISION}/PeriodicTableJSON.json"
)
BOWSER_LICENSE_URL = "https://creativecommons.org/licenses/by-sa/3.0/"
MENDELEEV_DB_URL = (
    "https://raw.githubusercontent.com/lmmentel/mendeleev/master/"
    "mendeleev/elements.db"
)
MENDELEEV_LICENSE_URL = "https://github.com/lmmentel/mendeleev/blob/master/LICENSE"
PUBCHEM_CID_URL = (
    "https://pubchem.ncbi.nlm.nih.gov/rest/pug/compound/name/"
    "{name}/cids/JSON"
)
PUBCHEM_DOWNLOAD_TERMS_URL = (
    "https://pubchem.ncbi.nlm.nih.gov/docs/downloads"
)
PUBCHEM_NCBI_POLICIES_URL = (
    "https://www.ncbi.nlm.nih.gov/home/about/policies/"
)
NIST_ASD_URL = "https://physics.nist.gov/cgi-bin/ASD/lines1.pl"
NIST_ASD_REFERENCE_URL = "https://physics.nist.gov/asd"
NIST_ASD_DOI_URL = "https://doi.org/10.18434/T4W30F"
NIST_LICENSE_URL = (
    "https://www.nist.gov/pml/atomic-spectra-database"
)

SOURCE_IDS = {
    "taha-elements-ccby",
    "bowser-periodic-table-json",
    "pubchem-pug-rest",
    "mendeleev-elements-db",
    "nist-asd",
}

EXPECTED_FIELDS = [
    "atomicNumber",
    "symbol",
    "name",
    "emissionLinesNm",
    "emissionSpectrumSource",
    "emissionSpectrumNote",
    "valenceElectrons",
    "magneticSusceptibilityVolume",
    "magneticSusceptibilityMass",
    "magneticSusceptibilityMolar",
    "liquidDensity",
    "molarVolume",
    "refractiveIndex",
    "mohsHardness",
    "brinellHardnessMpa",
    "vickersHardnessMpa",
    "bulkModulusGpa",
    "youngModulusGpa",
    "shearModulusGpa",
    "poissonRatio",
    "speedOfSoundMs",
    "costPer100g",
    "pricePerKgUsd",
    "pubchemCid",
    "rtecs",
    "nfpaHealth",
    "nfpaFlammability",
    "nfpaInstability",
    "nfpaSpecial",
    "neutronCrossSectionBarns",
    "halfLife",
    "halfLifeSeconds",
    "radioactive",
    "universeAbundance",
    "solarAbundance",
    "crustAbundance",
    "oceanAbundance",
    "meteoriteAbundance",
    "humanAbundance",
    "predictionFlags",
    "sourceIds",
    "alternativeNames",
    "casNumber",
    "appearance",
    "color",
    "gasPhase",
    "electricalType",
    "electricalConductivity",
    "resistivity",
    "superconductingPoint",
    "magneticOrdering",
    "curiePoint",
    "neelPoint",
    "criticalTemperature",
    "criticalPressure",
    "autoignitionPoint",
    "flashPoint",
    "dotHazardClass",
    "latinName",
    "discoverer",
]

PROPERTY_FIELDS = [
    field
    for field in EXPECTED_FIELDS
    if field not in {"atomicNumber", "symbol", "name"}
]

NUMERIC_OR_NULL_FIELDS = {
    "refractiveIndex",
    "mohsHardness",
    "brinellHardnessMpa",
    "vickersHardnessMpa",
    "bulkModulusGpa",
    "youngModulusGpa",
    "shearModulusGpa",
    "poissonRatio",
    "speedOfSoundMs",
    "pricePerKgUsd",
    "neutronCrossSectionBarns",
    "halfLifeSeconds",
    "electricalConductivity",
    "resistivity",
    "superconductingPoint",
    "curiePoint",
    "neelPoint",
    "criticalTemperature",
    "criticalPressure",
    "autoignitionPoint",
    "flashPoint",
}

INTEGER_OR_NULL_FIELDS = {
    "valenceElectrons",
    "pubchemCid",
    "nfpaHealth",
    "nfpaFlammability",
    "nfpaInstability",
    "nfpaSpecial",
}

STRING_OR_NULL_FIELDS = {
    "emissionSpectrumSource",
    "emissionSpectrumNote",
    "magneticSusceptibilityVolume",
    "magneticSusceptibilityMass",
    "magneticSusceptibilityMolar",
    "liquidDensity",
    "molarVolume",
    "costPer100g",
    "rtecs",
    "halfLife",
    "universeAbundance",
    "solarAbundance",
    "crustAbundance",
    "oceanAbundance",
    "meteoriteAbundance",
    "humanAbundance",
    "casNumber",
    "appearance",
    "color",
    "gasPhase",
    "electricalType",
    "magneticOrdering",
    "dotHazardClass",
    "latinName",
    "discoverer",
}

LIST_OF_STRINGS_OR_NULL_FIELDS = {
    "alternativeNames",
}

RENAME = {
    112: ("Copernicium", "Cn", "Ununbium", "Uub"),
    113: ("Nihonium", "Nh", "Ununtrium", "Uut"),
    114: ("Flerovium", "Fl", "Ununquadium", "Uuq"),
    115: ("Moscovium", "Mc", "Ununpentium", "Uup"),
    116: ("Livermorium", "Lv", "Ununhexium", "Uuh"),
    117: ("Tennessine", "Ts", "Ununseptium", "Uus"),
    118: ("Oganesson", "Og", "Ununoctium", "Uuo"),
}

NOBLE_CORE_ELECTRONS = {
    "He": 2,
    "Ne": 10,
    "Ar": 18,
    "Kr": 36,
    "Xe": 54,
    "Rn": 86,
}
SUBSHELL_CAPACITY = {"s": 2, "p": 6, "d": 10, "f": 14}
CAS_NUMBER_PATTERN = re.compile(r"\A\d{2,7}-\d{2}-\d\Z")
DOT_HAZARD_CLASS_PATTERN = re.compile(r"\A[1-9](?:\.\d)?(?:[A-H])?\Z")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--cache-dir",
        type=Path,
        default=DEFAULT_CACHE,
        help=f"Persistent upstream snapshot cache (default: {DEFAULT_CACHE})",
    )
    parser.add_argument(
        "--force-download",
        action="store_true",
        help="Refresh all cached source snapshots.",
    )
    parser.add_argument(
        "--workers",
        type=int,
        default=8,
        help="Concurrent PubChem/NIST requests (default: 8).",
    )
    return parser.parse_args()


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def request_bytes(
    url: str,
    *,
    timeout: int = 180,
    attempts: int = 4,
) -> bytes:
    request = urllib.request.Request(
        url,
        headers={
            "User-Agent": "PeriodicTableMaintain-extended-builder/1.0",
            "Accept": "*/*",
        },
    )
    last_error: Exception | None = None
    for attempt in range(1, attempts + 1):
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                return response.read()
        except (urllib.error.URLError, TimeoutError, ConnectionError) as error:
            last_error = error
            if attempt < attempts:
                time.sleep(attempt * 2)
    assert last_error is not None
    raise last_error


def download_snapshot(url: str, destination: Path, force: bool) -> bytes:
    if destination.exists() and destination.stat().st_size > 0 and not force:
        return destination.read_bytes()

    destination.parent.mkdir(parents=True, exist_ok=True)
    data = request_bytes(url)
    temporary = destination.with_name(destination.name + ".part")
    temporary.write_bytes(data)
    temporary.replace(destination)
    return data


def compact_number(value: float, digits: int = 6) -> str:
    if not math.isfinite(value):
        raise ValueError("Cannot format a non-finite number")
    return f"{value:.{digits}g}"


def finite_float(raw: Any) -> float | None:
    if raw is None:
        return None
    text = str(raw).strip()
    if not text:
        return None
    try:
        value = float(text)
    except (TypeError, ValueError):
        return None
    return value if math.isfinite(value) else None


def text_or_none(raw: Any) -> str | None:
    if raw is None:
        return None
    text = str(raw).strip()
    return text or None


def parse_alternative_names(raw: Any) -> list[str] | None:
    text = text_or_none(raw)
    if text is None:
        return None
    names = [item.strip() for item in text.split(",")]
    if any(not item for item in names):
        raise ValueError(f"Malformed alternative-name list: {text!r}")
    if len(names) != len(set(names)):
        raise ValueError(f"Duplicate alternative names: {text!r}")
    return names


def cas_checksum_is_valid(number: str) -> bool:
    if not CAS_NUMBER_PATTERN.fullmatch(number):
        return False
    digits = number.replace("-", "")
    checksum = sum(
        int(digit) * position
        for position, digit in enumerate(reversed(digits[:-1]), start=1)
    ) % 10
    return checksum == int(digits[-1])


def parse_cas_number(raw: Any) -> str | None:
    text = text_or_none(raw)
    if text is None:
        return None
    if not text.startswith("CAS"):
        raise ValueError(f"CAS number lacks the upstream CAS prefix: {text!r}")
    number = text[len("CAS") :].strip()
    if not cas_checksum_is_valid(number):
        raise ValueError(f"Invalid CAS number: {text!r}")
    return number


def value_with_unit(raw: Any, unit: str) -> str | None:
    value = finite_float(raw)
    if value is None:
        return None
    return f"{compact_number(value)} {unit}"


def percentage_with_unit(raw: Any) -> str | None:
    value = finite_float(raw)
    if value is None:
        return None
    return f"{compact_number(value)} % by mass"


def readable_duration(seconds: float) -> str:
    if seconds >= 365.25 * 86400:
        return f"{compact_number(seconds / (365.25 * 86400))} years"
    if seconds >= 86400:
        return f"{compact_number(seconds / 86400)} days"
    if seconds >= 3600:
        return f"{compact_number(seconds / 3600)} hours"
    if seconds >= 1:
        return f"{compact_number(seconds)} seconds"
    if seconds >= 1e-3:
        return f"{compact_number(seconds * 1e3)} milliseconds"
    return f"{compact_number(seconds)} seconds"


def parse_electron_count(configuration: str) -> int:
    """Count electrons in the scrambled upstream configuration column."""
    match = re.fullmatch(r"(?:\[(\w+)\])?(.*)", configuration.strip())
    if not match:
        raise ValueError(f"Unparseable electron configuration: {configuration}")
    core, rest = match.groups()
    electrons = NOBLE_CORE_ELECTRONS.get(core, 0) if core else 0
    if core and core not in NOBLE_CORE_ELECTRONS:
        raise ValueError(f"Unknown noble-gas core {core!r}")

    while rest:
        head = re.match(r"^([1-9])([spdf])", rest)
        if not head:
            raise ValueError(f"Unparseable electron configuration: {configuration}")
        _shell, subshell = head.groups()
        digits_match = re.match(r"^\d+", rest[2:])
        digits = digits_match.group(0) if digits_match else ""
        chosen: int | None = None
        for length in range(min(len(digits), 2), 0, -1):
            candidate = int(digits[:length])
            remainder = rest[2 + length :]
            if (
                1 <= candidate <= SUBSHELL_CAPACITY[subshell]
                and (
                    not remainder
                    or re.match(r"^[1-9][spdf]", remainder) is not None
                )
            ):
                chosen = length
                break
        if chosen is None:
            raise ValueError(f"Unparseable electron configuration: {configuration}")
        electrons += int(digits[:chosen])
        rest = rest[2 + chosen :]
    return electrons


def load_taha_rows(data: bytes) -> list[dict[str, str]]:
    text = data.decode("utf-8-sig")
    rows = list(csv.DictReader(io.StringIO(text)))
    if len(rows) != 118:
        raise ValueError(f"Expected 118 Taha rows, got {len(rows)}")
    if [int(row["Atomic_Number"]) for row in rows] != list(range(1, 119)):
        raise ValueError("Taha rows are not ordered by atomic number 1..118")
    required = {
        "Name",
        "Symbol",
        "Atomic_Number",
        "Electron_Configuration",
        "RTECS_Number",
        "Valence",
        "Mass_Magnetic_Susceptibility",
        "Molar_Magnetic_Susceptibility",
        "Volume_Magnetic_Susceptibility",
        "Density_Liquid",
        "Molar_Volume",
        "Refractive_Index",
        "Mohs_Hardness",
        "Brinell_Hardness",
        "Vickers_Hardness",
        "Bulk_Modulus",
        "Young_Modulus",
        "Shear_Modulus",
        "Poisson_Ratio",
        "Speed_of_Sound",
        "NFPA_Fire_Rating",
        "NFPA_Health_Rating",
        "NFPA_Reactivity_Rating",
        "Neutron_Cross_Section",
        "HalfLife",
        "Percent_in_Universe",
        "Percent_in_Sun",
        "Percent_in_Earths_Crust",
        "Percent_in_Oceans",
        "Percent_in_Meteorites",
        "Percent_in_Humans",
        "CID_Number",
    }
    missing = required - set(rows[0])
    if missing:
        raise ValueError(f"Taha source is missing columns: {sorted(missing)}")
    return rows


def load_bowser_rows(data: bytes) -> dict[int, dict[str, Any]]:
    parsed = json.loads(data.decode("utf-8"))
    rows = parsed.get("elements")
    if not isinstance(rows, list):
        raise ValueError("Bowser snapshot lacks an elements list")

    result: dict[int, dict[str, Any]] = {}
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("Bowser element entry is not an object")
        atomic_number = row.get("number")
        if (
            isinstance(atomic_number, bool)
            or not isinstance(atomic_number, int)
            or not 1 <= atomic_number <= 119
        ):
            raise ValueError(f"Invalid Bowser atomic number: {atomic_number!r}")
        if atomic_number in result:
            raise ValueError(f"Duplicate Bowser atomic number: {atomic_number}")
        for field in ("name", "symbol"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError(
                    f"Bowser Z={atomic_number} lacks a valid {field}"
                )
        appearance = row.get("appearance")
        if appearance is not None and not isinstance(appearance, str):
            raise ValueError(f"Bowser Z={atomic_number} appearance is not text")
        result[atomic_number] = row

    if set(result) != set(range(1, 120)):
        raise ValueError("Bowser snapshot does not contain Z=1..119 exactly once")
    return result


def unscramble_rtecs(rows: list[dict[str, str]]) -> list[str | None]:
    """Undo the upstream interleaved reshape bug for the RTECS column.

    The source's configurations, specific heat, and RTECS columns are rotated
    by one permutation. A neutral atom's configuration has a unique electron
    count from 1 to 118, so that count identifies the target element.
    """
    targets = [
        parse_electron_count(row["Electron_Configuration"]) for row in rows
    ]
    if sorted(targets) != list(range(1, 119)):
        raise ValueError("Could not recover a unique RTECS permutation")

    corrected: list[str | None] = [None] * 118
    for source_index, target_atomic_number in enumerate(targets):
        raw = text_or_none(rows[source_index]["RTECS_Number"])
        if raw is None:
            continue
        if not raw.startswith("RTECS"):
            raise ValueError(
                f"RTECS value lacks prefix at source row {source_index + 1}: {raw}"
            )
        corrected[target_atomic_number - 1] = raw[len("RTECS") :]

    anchors = {
        3: "OJ5540000",
        79: "MD5070000",
    }
    for atomic_number, expected in anchors.items():
        actual = corrected[atomic_number - 1]
        if actual != expected:
            raise ValueError(
                f"RTECS unscramble anchor failed for Z={atomic_number}: "
                f"{actual!r} != {expected!r}"
            )
    return corrected


def integer_or_none(raw: Any) -> int | None:
    value = finite_float(raw)
    if value is None:
        return None
    if not value.is_integer():
        raise ValueError(f"Expected integer, got {raw!r}")
    return int(value)


def scaled_number(raw: Any, divisor: float) -> float | None:
    value = finite_float(raw)
    if value is None:
        return None
    return value / divisor


class NistTableParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.tables: list[list[list[str]]] = []
        self._table: list[list[str]] | None = None
        self._row: list[str] | None = None
        self._cell: list[str] | None = None

    def handle_starttag(
        self, tag: str, attrs: list[tuple[str, str | None]]
    ) -> None:
        tag = tag.lower()
        if tag == "table":
            self._table = []
        elif tag == "tr" and self._table is not None:
            self._row = []
        elif tag in {"th", "td"} and self._row is not None:
            self._cell = []
        elif tag == "br" and self._cell is not None:
            self._cell.append(" ")

    def handle_data(self, data: str) -> None:
        if self._cell is not None:
            self._cell.append(data)

    def handle_endtag(self, tag: str) -> None:
        tag = tag.lower()
        if tag in {"th", "td"} and self._cell is not None:
            assert self._row is not None
            self._row.append(" ".join("".join(self._cell).split()))
            self._cell = None
        elif tag == "tr" and self._row is not None:
            assert self._table is not None
            if self._row:
                self._table.append(self._row)
            self._row = None
        elif tag == "table" and self._table is not None:
            self.tables.append(self._table)
            self._table = None


def parse_nist_visible_lines(document: str) -> list[float]:
    parser = NistTableParser()
    parser.feed(document)
    observed_lines: dict[float, float] = {}
    fallback_lines: set[float] = set()

    for table in parser.tables:
        header_index = next(
            (
                index
                for index, row in enumerate(table)
                if any(
                    cell.lower().startswith("observed wavelength")
                    for cell in row
                )
            ),
            None,
        )
        if header_index is None:
            continue
        header = table[header_index]
        observed_column = next(
            index
            for index, cell in enumerate(header)
            if cell.lower().startswith("observed wavelength")
        )
        intensity_column = next(
            (
                index
                for index, cell in enumerate(header)
                if cell.lower().startswith("rel. int.")
            ),
            None,
        )

        for row in table[header_index + 1 :]:
            if observed_column >= len(row):
                continue
            observed_text = html.unescape(row[observed_column]).replace("−", "-")
            wavelength_match = re.search(r"-?\d+(?:\.\d+)?", observed_text)
            if not wavelength_match:
                continue
            wavelength = round(float(wavelength_match.group(0)), 4)
            if not 380.0 <= wavelength <= 780.0:
                continue
            fallback_lines.add(wavelength)
            if intensity_column is None or intensity_column >= len(row):
                continue
            intensity_text = row[intensity_column].replace("−", "-")
            intensity_match = re.search(r"-?\d+(?:\.\d+)?", intensity_text)
            if intensity_match:
                intensity = float(intensity_match.group(0))
                if math.isfinite(intensity) and intensity > 0:
                    observed_lines[wavelength] = max(
                        observed_lines.get(wavelength, 0.0),
                        intensity,
                    )

    if observed_lines:
        strongest = sorted(
            observed_lines.items(),
            key=lambda item: (-item[1], item[0]),
        )[:12]
        return sorted(wavelength for wavelength, _intensity in strongest)

    return sorted(fallback_lines)[:12]


def nist_query_url(symbol: str) -> str:
    params = {
        "spectra": f"{symbol} I",
        "limits_type": "1",
        "low_w": "380",
        "upp_w": "780",
        "unit": "1",
        "submit": "Retrieve Data",
        "de": "0",
        "format": "0",
        "line_out": "0",
        "en_unit": "0",
        "output": "0",
        "bibrefs": "1",
        "page_size": "15",
        "show_obs_wl": "1",
        "show_calc_wl": "1",
        "unc_out": "1",
        "order_out": "0",
        "show_av": "2",
        "tsb_value": "0",
        "A_out": "0",
        "intens_out": "on",
        "max_str": "",
        "allowed_out": "1",
        "forbid_out": "1",
        "conf_out": "on",
        "term_out": "on",
        "enrg_out": "on",
        "J_out": "on",
    }
    return NIST_ASD_URL + "?" + urllib.parse.urlencode(params)


def fetch_nist_lines(
    atomic_number: int,
    symbol: str,
    cache_dir: Path,
    force: bool,
) -> tuple[list[float], str]:
    url = nist_query_url(symbol)
    path = cache_dir / f"nist-emission-{atomic_number:03d}-{symbol}.html"
    if path.exists() and path.stat().st_size > 0 and not force:
        document = path.read_text(encoding="utf-8", errors="replace")
    else:
        try:
            data = request_bytes(url)
        except urllib.error.HTTPError as error:
            if error.code == 404:
                data = b""
            else:
                raise
        document = data.decode("utf-8", errors="replace")
        path.parent.mkdir(parents=True, exist_ok=True)
        if not document:
            document = "<!-- NIST returned no spectrum record -->"
        path.write_text(document, encoding="utf-8", newline="\n")
    return parse_nist_visible_lines(document), url


def fetch_pubchem_cids(
    rows: list[dict[str, str]],
    cache_path: Path,
    force: bool,
    workers: int,
) -> dict[int, int | None]:
    if cache_path.exists() and not force:
        cached = json.loads(cache_path.read_text(encoding="utf-8"))
        result = {
            int(item["atomicNumber"]): item["pubchemCid"]
            for item in cached["elements"]
        }
        if set(result) == set(range(1, 119)):
            return result

    def lookup(atomic_number: int, name: str) -> tuple[int, int | None]:
        url = PUBCHEM_CID_URL.format(name=urllib.parse.quote(name, safe=""))
        try:
            data = request_bytes(url, timeout=60, attempts=3)
            parsed = json.loads(data)
            cids = parsed.get("IdentifierList", {}).get("CID", [])
            if len(cids) != 1:
                return atomic_number, None
            cid = int(cids[0])
            return atomic_number, cid if cid > 0 else None
        except (urllib.error.URLError, TimeoutError, ValueError):
            return atomic_number, None

    queries: list[tuple[int, str]] = []
    for row in rows:
        atomic_number = int(row["Atomic_Number"])
        name = RENAME.get(atomic_number, (row["Name"],))[0]
        queries.append((atomic_number, name))

    result: dict[int, int | None] = {}
    with concurrent.futures.ThreadPoolExecutor(
        max_workers=max(1, workers)
    ) as executor:
        for atomic_number, cid in executor.map(
            lambda args: lookup(*args), queries
        ):
            result[atomic_number] = cid

    cache_path.parent.mkdir(parents=True, exist_ok=True)
    cache_path.write_text(
        json.dumps(
            {
                "source": PUBCHEM_CID_URL,
                "elements": [
                    {
                        "atomicNumber": atomic_number,
                        "pubchemCid": result[atomic_number],
                    }
                    for atomic_number in range(1, 119)
                ],
            },
            ensure_ascii=True,
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )
    return result


def load_mendeleev(path: Path) -> dict[int, dict[str, Any]]:
    connection = sqlite3.connect(f"file:{path.as_posix()}?mode=ro", uri=True)
    connection.row_factory = sqlite3.Row
    try:
        rows = connection.execute(
            """
            SELECT
                atomic_number,
                symbol,
                price_per_kg,
                is_radioactive,
                abundance_crust,
                abundance_sea,
                discoverers
            FROM elements
            WHERE atomic_number BETWEEN 1 AND 118
            ORDER BY atomic_number
            """
        ).fetchall()
    finally:
        connection.close()
    result = {int(row["atomic_number"]): dict(row) for row in rows}
    if set(result) != set(range(1, 119)):
        raise ValueError("Mendeleev database does not contain Z=1..118")
    return result


def source_definitions(
    taha_sha: str,
    bowser_sha: str,
    mendeleev_sha: str,
) -> list[dict[str, Any]]:
    return [
        {
            "id": "taha-elements-ccby",
            "title": "Properties of the elements (Taha Ahmed, dataset snapshot "
            "archived at a pinned GitHub commit)",
            "url": TAHA_CSV_URL,
            "doi": TAHA_DOI_URL,
            "license": "CC BY 4.0",
            "licenseUrl": TAHA_LICENSE_URL,
            "attribution": '"Properties of the elements" by Taha Ahmed, '
            "licensed under CC BY 4.0; generated file applies the documented "
            "row-permutation correction and unit normalization.",
            "licenseNote": "The Figshare DOI record declares CC BY 4.0. The "
            "pinned GitHub mirror carries the bytes but is not independent "
            "license evidence; upstream compilation provenance remains a "
            "separate due-diligence item.",
            "sha256": taha_sha,
            "accessedDate": date.today().isoformat(),
        },
        {
            "id": "bowser-periodic-table-json",
            "title": "Periodic-Table-JSON by Bowserinator and contributors "
            "(pinned snapshot)",
            "url": BOWSER_JSON_URL,
            "revision": BOWSER_REVISION,
            "license": "CC BY-SA 3.0",
            "licenseUrl": BOWSER_LICENSE_URL,
            "attribution": "Periodic-Table-JSON by Bowserinator and "
            "contributors, licensed under CC BY-SA 3.0; appearance strings "
            f"extracted from revision {BOWSER_REVISION}.",
            "modification": "Only appearance strings were extracted. Leading "
            "and trailing whitespace was trimmed, and blank values are "
            "represented as JSON null.",
            "licenseNote": "The upstream project declares CC BY-SA 3.0. "
            "Preserve attribution and license information when redistributing "
            "these extracted appearance values, and comply with the "
            "ShareAlike terms for adapted material.",
            "sha256": bowser_sha,
            "accessedDate": date.today().isoformat(),
        },
        {
            "id": "pubchem-pug-rest",
            "title": "PubChem PUG REST compound-name CID lookup",
            "url": PUBCHEM_CID_URL,
            "license": "PubChem/NCBI terms; free-to-use database with "
            "contributor-specific licensing",
            "licenseUrl": PUBCHEM_DOWNLOAD_TERMS_URL,
            "termsUrl": PUBCHEM_NCBI_POLICIES_URL,
            "attribution": "PubChem PUG REST name-to-CID lookup. Cite "
            "PubChem and the individual records where applicable.",
            "citation": "Kim S, Chen J, Cheng T, et al. PubChem 2025 "
            "update. Nucleic Acids Res. 2025;53(D1):D1516-D1525. "
            "doi:10.1093/nar/gkae1059.",
            "licenseNote": "Only exact-English-name CID lookups are retained. "
            "PubChem records can combine government and contributor data, so "
            "record-level provenance should be checked before commercial "
            "redistribution.",
            "accessedDate": date.today().isoformat(),
        },
        {
            "id": "mendeleev-elements-db",
            "title": "Mendeleev open element database",
            "url": MENDELEEV_DB_URL,
            "license": "MIT",
            "licenseUrl": MENDELEEV_LICENSE_URL,
            "copyright": "Copyright (c) 2015 Lukasz Mentel",
            "licenseText": "The MIT License (MIT)\n\n"
            "Copyright (c) 2015 Lukasz Mentel\n\n"
            "Permission is hereby granted, free of charge, to any person "
            "obtaining a copy of this software and associated documentation "
            "files (the \"Software\"), to deal in the Software without "
            "restriction, including without limitation the rights to use, "
            "copy, modify, merge, publish, distribute, sublicense, and/or "
            "sell copies of the Software, and to permit persons to whom the "
            "Software is furnished to do so, subject to the following "
            "conditions:\n\n"
            "The above copyright notice and this permission notice shall be "
            "included in all copies or substantial portions of the "
            "Software.\n\n"
            "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY "
            "KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE "
            "WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR "
            "PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR "
            "COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER "
            "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, "
            "ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE "
            "USE OR OTHER DEALINGS IN THE SOFTWARE.",
            "licenseNote": "The Mendeleev property metadata cite the CRC "
            "Handbook for abundance fields and an English Wikipedia revision "
            "(enwiki:1262554464) for price_per_kg. Discoverer values are "
            "retained as source-reported free text without normalization.",
            "sha256": mendeleev_sha,
            "accessedDate": date.today().isoformat(),
        },
        {
            "id": "nist-asd",
            "title": "NIST Atomic Spectra Database, neutral-atom visible lines",
            "url": NIST_ASD_URL,
            "referenceUrl": NIST_ASD_REFERENCE_URL,
            "doi": NIST_ASD_DOI_URL,
            "license": "NIST Standard Reference Database 78; copyright U.S. "
            "Department of Commerce; all rights reserved",
            "licenseUrl": NIST_LICENSE_URL,
            "attribution": "Kramida, A., Ralchenko, Yu., Reader, J., and NIST "
            "ASD Team (2024). NIST Atomic Spectra Database (version 5.12). "
            "National Institute of Standards and Technology, Gaithersburg, "
            "MD. DOI 10.18434/T4W30F.",
            "licenseNote": "The NIST page marks ASD as SRD 78 and states "
            "copyright with all rights reserved; it does not explicitly grant "
            "offline redistribution rights. Confirm permission before public "
            "release.",
            "accessedDate": date.today().isoformat(),
        },
    ]


def field_sources() -> dict[str, list[str]]:
    return {
        "emissionLinesNm": ["nist-asd"],
        "emissionSpectrumSource": ["nist-asd"],
        "emissionSpectrumNote": ["nist-asd"],
        "valenceElectrons": ["taha-elements-ccby"],
        "magneticSusceptibilityVolume": ["taha-elements-ccby"],
        "magneticSusceptibilityMass": ["taha-elements-ccby"],
        "magneticSusceptibilityMolar": ["taha-elements-ccby"],
        "liquidDensity": ["taha-elements-ccby"],
        "molarVolume": ["taha-elements-ccby"],
        "refractiveIndex": ["taha-elements-ccby"],
        "mohsHardness": ["taha-elements-ccby"],
        "brinellHardnessMpa": ["taha-elements-ccby"],
        "vickersHardnessMpa": ["taha-elements-ccby"],
        "bulkModulusGpa": ["taha-elements-ccby"],
        "youngModulusGpa": ["taha-elements-ccby"],
        "shearModulusGpa": ["taha-elements-ccby"],
        "poissonRatio": ["taha-elements-ccby"],
        "speedOfSoundMs": ["taha-elements-ccby"],
        "costPer100g": ["mendeleev-elements-db"],
        "pricePerKgUsd": ["mendeleev-elements-db"],
        "pubchemCid": ["pubchem-pug-rest"],
        "rtecs": ["taha-elements-ccby"],
        "nfpaHealth": ["taha-elements-ccby"],
        "nfpaFlammability": ["taha-elements-ccby"],
        "nfpaInstability": ["taha-elements-ccby"],
        "nfpaSpecial": [],
        "neutronCrossSectionBarns": ["taha-elements-ccby"],
        "halfLife": ["taha-elements-ccby"],
        "halfLifeSeconds": ["taha-elements-ccby"],
        "radioactive": ["mendeleev-elements-db", "taha-elements-ccby"],
        "universeAbundance": ["taha-elements-ccby"],
        "solarAbundance": ["taha-elements-ccby"],
        "crustAbundance": ["mendeleev-elements-db", "taha-elements-ccby"],
        "oceanAbundance": ["mendeleev-elements-db", "taha-elements-ccby"],
        "meteoriteAbundance": ["taha-elements-ccby"],
        "humanAbundance": ["taha-elements-ccby"],
        "predictionFlags": ["taha-elements-ccby", "nist-asd"],
        "sourceIds": [
            "taha-elements-ccby",
            "bowser-periodic-table-json",
            "pubchem-pug-rest",
            "mendeleev-elements-db",
            "nist-asd",
        ],
        "alternativeNames": ["taha-elements-ccby"],
        "casNumber": ["taha-elements-ccby"],
        "appearance": ["bowser-periodic-table-json"],
        "color": ["taha-elements-ccby"],
        "gasPhase": ["taha-elements-ccby"],
        "electricalType": ["taha-elements-ccby"],
        "electricalConductivity": ["taha-elements-ccby"],
        "resistivity": ["taha-elements-ccby"],
        "superconductingPoint": ["taha-elements-ccby"],
        "magneticOrdering": ["taha-elements-ccby"],
        "curiePoint": ["taha-elements-ccby"],
        "neelPoint": ["taha-elements-ccby"],
        "criticalTemperature": ["taha-elements-ccby"],
        "criticalPressure": ["taha-elements-ccby"],
        "autoignitionPoint": ["taha-elements-ccby"],
        "flashPoint": ["taha-elements-ccby"],
        "dotHazardClass": ["taha-elements-ccby"],
        "latinName": [],
        "discoverer": ["mendeleev-elements-db"],
    }


def build_document(
    taha_rows: list[dict[str, str]],
    bowser_rows: dict[int, dict[str, Any]],
    pubchem_cids: dict[int, int | None],
    mendeleev_rows: dict[int, dict[str, Any]],
    nist_rows: dict[int, list[float]],
    sources: list[dict[str, Any]],
) -> dict[str, Any]:
    corrected_rtecs = unscramble_rtecs(taha_rows)
    elements: list[dict[str, Any]] = []

    for row in taha_rows:
        atomic_number = int(row["Atomic_Number"])
        mendeleev = mendeleev_rows[atomic_number]
        if atomic_number in RENAME:
            name, symbol, _old_name, _old_symbol = RENAME[atomic_number]
            expected_old_name = RENAME[atomic_number][2]
            expected_old_symbol = RENAME[atomic_number][3]
            if row["Name"] != expected_old_name or row["Symbol"] != expected_old_symbol:
                raise ValueError(f"Unexpected pre-IUPAC identity for Z={atomic_number}")
        else:
            name = row["Name"]
            symbol = row["Symbol"]

        bowser = bowser_rows[atomic_number]
        if bowser["symbol"] != symbol:
            raise ValueError(
                f"Bowser identity mismatch for Z={atomic_number}: "
                f"{bowser['symbol']!r} != {symbol!r}"
            )
        appearance = text_or_none(bowser["appearance"])
        alternative_names = parse_alternative_names(row["Alternate_Names"])
        cas_number = parse_cas_number(row["CAS_Number"])

        raw_half_life = finite_float(row["HalfLife"])
        if raw_half_life is not None and raw_half_life <= 0:
            raw_half_life = None

        radioactive = bool(mendeleev["is_radioactive"]) or raw_half_life is not None
        price_per_kg = finite_float(mendeleev["price_per_kg"])
        cost_per_100g = (
            f"{compact_number(price_per_kg / 10.0)} USD/100 g"
            if price_per_kg is not None and price_per_kg > 0
            else None
        )

        crust = value_with_unit(mendeleev["abundance_crust"], "mg/kg")
        ocean = value_with_unit(mendeleev["abundance_sea"], "mg/L")
        if crust is None:
            crust = percentage_with_unit(row["Percent_in_Earths_Crust"])
        if ocean is None:
            ocean = percentage_with_unit(row["Percent_in_Oceans"])

        emission_lines = nist_rows.get(atomic_number, [])
        emission_source = (
            f"NIST ASD v5.12, {symbol} I observed lines in air, "
            "380-780 nm; DOI 10.18434/T4W30F"
            if emission_lines
            else None
        )
        emission_note = (
            "Up to 12 strongest experimentally observed neutral-atom lines "
            "were retained from the NIST ASD query; relative intensities are "
            "selection metadata and are not stored in this field."
            if emission_lines
            else "The NIST ASD neutral-atom query returned no suitable "
            "experimentally observed lines in 380-780 nm."
        )

        source_ids: list[str] = ["taha-elements-ccby"]
        if appearance is not None:
            source_ids.append("bowser-periodic-table-json")
        if pubchem_cids.get(atomic_number) is not None:
            source_ids.append("pubchem-pug-rest")
        source_ids.append("mendeleev-elements-db")
        # The note records the NIST query even when no observed line is usable.
        source_ids.append("nist-asd")

        prediction_flags: list[str] = []
        element = {
            "atomicNumber": atomic_number,
            "symbol": symbol,
            "name": name,
            "emissionLinesNm": emission_lines or None,
            "emissionSpectrumSource": emission_source,
            "emissionSpectrumNote": emission_note,
            "valenceElectrons": integer_or_none(row["Valence"]),
            "magneticSusceptibilityVolume": value_with_unit(
                row["Volume_Magnetic_Susceptibility"],
                "(dimensionless SI volume susceptibility)",
            ),
            "magneticSusceptibilityMass": value_with_unit(
                row["Mass_Magnetic_Susceptibility"],
                "m^3/kg",
            ),
            "magneticSusceptibilityMolar": value_with_unit(
                row["Molar_Magnetic_Susceptibility"],
                "m^3/mol",
            ),
            "liquidDensity": value_with_unit(row["Density_Liquid"], "kg/m^3"),
            "molarVolume": value_with_unit(row["Molar_Volume"], "m^3/mol"),
            "refractiveIndex": finite_float(row["Refractive_Index"]),
            "mohsHardness": scaled_number(row["Mohs_Hardness"], 1e6),
            "brinellHardnessMpa": scaled_number(row["Brinell_Hardness"], 1e6),
            "vickersHardnessMpa": scaled_number(row["Vickers_Hardness"], 1e6),
            "bulkModulusGpa": scaled_number(row["Bulk_Modulus"], 1e9),
            "youngModulusGpa": scaled_number(row["Young_Modulus"], 1e9),
            "shearModulusGpa": scaled_number(row["Shear_Modulus"], 1e9),
            "poissonRatio": finite_float(row["Poisson_Ratio"]),
            "speedOfSoundMs": finite_float(row["Speed_of_Sound"]),
            "costPer100g": cost_per_100g,
            "pricePerKgUsd": price_per_kg,
            "pubchemCid": pubchem_cids.get(atomic_number),
            "rtecs": corrected_rtecs[atomic_number - 1],
            "nfpaHealth": integer_or_none(row["NFPA_Health_Rating"]),
            "nfpaFlammability": integer_or_none(row["NFPA_Fire_Rating"]),
            "nfpaInstability": integer_or_none(row["NFPA_Reactivity_Rating"]),
            "nfpaSpecial": None,
            "neutronCrossSectionBarns": finite_float(
                row["Neutron_Cross_Section"]
            ),
            "halfLife": readable_duration(raw_half_life)
            if raw_half_life is not None
            else None,
            "halfLifeSeconds": raw_half_life,
            "radioactive": radioactive,
            "universeAbundance": percentage_with_unit(
                row["Percent_in_Universe"]
            ),
            "solarAbundance": percentage_with_unit(row["Percent_in_Sun"]),
            "crustAbundance": crust,
            "oceanAbundance": ocean,
            "meteoriteAbundance": percentage_with_unit(
                row["Percent_in_Meteorites"]
            ),
            "humanAbundance": percentage_with_unit(row["Percent_in_Humans"]),
            "predictionFlags": prediction_flags,
            "sourceIds": source_ids,
            "alternativeNames": alternative_names,
            "casNumber": cas_number,
            "appearance": appearance,
            "color": text_or_none(row["Color"]),
            "gasPhase": text_or_none(row["Gas_phase"]),
            "electricalType": text_or_none(row["Electrical_Type"]),
            "electricalConductivity": finite_float(
                row["Electrical_Conductivity"]
            ),
            "resistivity": finite_float(row["Resistivity"]),
            "superconductingPoint": finite_float(
                row["Superconducting_Point"]
            ),
            "magneticOrdering": text_or_none(row["Magnetic_Type"]),
            "curiePoint": finite_float(row["Curie_Point"]),
            "neelPoint": finite_float(row["Neel_Point"]),
            "criticalTemperature": finite_float(
                row["Critical_Temperature"]
            ),
            "criticalPressure": finite_float(row["Critical_Pressure"]),
            "autoignitionPoint": finite_float(
                row["Autoignition_Point"]
            ),
            "flashPoint": finite_float(row["Flashpoint"]),
            "dotHazardClass": text_or_none(row["DOT_Hazard_Class"]),
            "latinName": None,
            "discoverer": text_or_none(mendeleev["discoverers"]),
        }
        if list(element) != EXPECTED_FIELDS:
            raise ValueError(f"Unexpected field order for Z={atomic_number}")
        elements.append(element)

    metadata = {
        "schemaVersion": 1,
        "generatedDate": date.today().isoformat(),
        "fieldOrder": EXPECTED_FIELDS,
        "sources": sources,
        "fieldSources": field_sources(),
        "fieldSemantics": {
            "emissionLinesNm": "Ascending wavelengths in nanometres for up to "
            "12 strongest experimentally observed neutral-atom lines in air, "
            "380-780 nm. Null when NIST returned no suitable observed lines.",
            "emissionSpectrumSource": "Human-readable NIST query/citation "
            "for populated emission lines; null when emissionLinesNm is null.",
            "emissionSpectrumNote": "Why lines were selected or why the "
            "spectrum was intentionally left empty.",
            "valenceElectrons": "The source 'Valence' count for the element. "
            "Transition-metal conventions can differ from a literal sum of "
            "the outermost s and d electrons; no alternative count is guessed.",
            "magneticSusceptibilityVolume": "String containing the "
            "dimensionless SI volume susceptibility.",
            "magneticSusceptibilityMass": "String with SI mass susceptibility "
            "in m^3/kg.",
            "magneticSusceptibilityMolar": "String with SI molar "
            "susceptibility in m^3/mol.",
            "liquidDensity": "String in kg/m^3 at the source's stated "
            "liquid measurement condition.",
            "molarVolume": "String in m^3/mol at the source reference state; "
            "allotrope and phase dependent.",
            "refractiveIndex": "Dimensionless refractive index from the "
            "source; wavelength is not specified upstream.",
            "mohsHardness": "Dimensionless Mohs scratch hardness. The source "
            "stored this scale multiplied by 10^6; it is divided back here.",
            "brinellHardnessMpa": "Brinell hardness converted from pascal to "
            "megapascal (MPa).",
            "vickersHardnessMpa": "Vickers hardness converted from pascal to "
            "megapascal (MPa).",
            "bulkModulusGpa": "Bulk modulus converted from pascal to "
            "gigapascal (GPa).",
            "youngModulusGpa": "Young's modulus converted from pascal to "
            "gigapascal (GPa).",
            "shearModulusGpa": "Shear modulus converted from pascal to "
            "gigapascal (GPa).",
            "poissonRatio": "Dimensionless Poisson ratio.",
            "speedOfSoundMs": "Speed of sound in m/s; measurement condition "
            "is not fully specified upstream.",
            "costPer100g": "String in USD/100 g derived by dividing the "
            "Mendeleev USD/kg price by ten. The upstream uses the lower end "
            "of reported ranges and can be historical.",
            "pricePerKgUsd": "Numeric USD/kg price retained for audit.",
            "pubchemCid": "Single exact-English-name PubChem compound-name "
            "lookup; null when the lookup was missing or ambiguous.",
            "rtecs": "RTECS identifier with upstream prefix removed after "
            "recovering the source's documented interleaved row permutation.",
            "nfpaHealth": "NFPA 704 health rating, 0-4.",
            "nfpaFlammability": "NFPA 704 flammability/fire rating, 0-4.",
            "nfpaInstability": "NFPA 704 instability/reactivity rating, 0-4.",
            "nfpaSpecial": "NFPA 704 special-hazard code such as W, OX, or SA; "
            "null when the selected source does not provide a traceable code.",
            "neutronCrossSectionBarns": "Source-reported neutron cross "
            "section in barns; qualifiers are not present upstream.",
            "halfLife": "Human-readable half-life of the source's "
            "representative/longest-lived nuclide; null for source Inf.",
            "halfLifeSeconds": "Original finite half-life in seconds for "
            "audit; null for stable/no-finite-half-life elements.",
            "radioactive": "True when Mendeleev marks the element radioactive "
            "or the source supplies a finite half-life.",
            "universeAbundance": "String mass percentage in the universe.",
            "solarAbundance": "String mass percentage in the Sun.",
            "crustAbundance": "String mass abundance. Mendeleev mg/kg is "
            "preferred; Taha mass percent is used only when mg/kg is absent.",
            "oceanAbundance": "String mass abundance. Mendeleev mg/L is "
            "preferred; Taha mass percent is used only when mg/L is absent.",
            "meteoriteAbundance": "String mass percentage in meteorites from "
            "the Taha source snapshot.",
            "humanAbundance": "String mass percentage in humans from the "
            "Taha source snapshot; this is a reference composition, not a "
            "medical or biological measurement for an individual.",
            "predictionFlags": "Field names explicitly marked as predictions "
            "by a selected source. Empty means no retained field was marked "
            "predicted.",
            "sourceIds": "Union of source identifiers that supplied at least "
            "one retained field for this element.",
            "alternativeNames": "Source-provided alternative names split on "
            "commas, trimmed, and kept in source order. Null when the source "
            "field is blank. No placeholder symbols or inferred aliases are "
            "added.",
            "casNumber": "CAS Registry Number with the upstream literal CAS "
            "prefix removed. The format and check digit are validated.",
            "appearance": "Free-text appearance description provided by the "
            "pinned Bowser snapshot. Null when that source field is blank; the "
            "text is not normalized.",
            "color": "Source-reported color description. Null when blank.",
            "gasPhase": "Source classification from Taha's Gas_phase column "
            "(for example, Monoatomic or Diatomic), not an inferred standard "
            "physical phase. Null when blank.",
            "electricalType": "Source-reported electrical classification "
            "such as Conductor, Semiconductor, or Insulator. Null when blank.",
            "electricalConductivity": "Numeric electrical conductivity in "
            "siemens per metre (S/m).",
            "resistivity": "Numeric electrical resistivity in ohm metres "
            "(ohm*m).",
            "superconductingPoint": "Numeric superconducting critical "
            "temperature in kelvin (K).",
            "magneticOrdering": "Source-reported magnetic-order "
            "classification such as Diamagnetic, Paramagnetic, "
            "Ferromagnetic, or Antiferromagnetic. Null when blank.",
            "curiePoint": "Numeric Curie temperature in kelvin (K).",
            "neelPoint": "Numeric Neel temperature in kelvin (K).",
            "criticalTemperature": "Numeric critical temperature in kelvin "
            "(K).",
            "criticalPressure": "Numeric critical pressure in pascals (Pa).",
            "autoignitionPoint": "Numeric autoignition temperature in kelvin "
            "(K).",
            "flashPoint": "Numeric flash point in kelvin (K).",
            "dotHazardClass": "DOT hazard class or division retained as a "
            "string so formatting and leading zeros are not altered.",
            "latinName": "Always null. No reliable pinned source was found "
            "that clearly distinguishes Latin names from alternative names; "
            "Latin names are not inferred from symbols or other fields.",
            "discoverer": "Discoverer text reported verbatim by the Mendeleev "
            "database. It may name people, institutions, teams, or "
            "'Known to the ancients'; values are not normalized or mapped to "
            "individual people.",
        },
        "notes": [
            "All absent scalar values are JSON null. Empty strings are never "
            "used as missing-value sentinels; predictionFlags is an empty list "
            "when no selected source marks a retained field as predicted.",
            "No property is inferred from element group, family, category, "
            "or period.",
            "The Taha source snapshot has three interleaved column families. "
            "Only RTECS is consumed here; its row permutation is recovered "
            "from the electron configurations and checked against verified "
            "Li and Au anchors.",
            "The original source's Inf half-life sentinel is converted to "
            "null; stable elements remain radioactive=false unless another "
            "selected source says otherwise.",
            "NIST emission lines are observed neutral-atom wavelengths only. "
            "Ritz-only/calculated wavelengths and predicted lines are not "
            "substituted when observations are absent.",
            "Mendeleev price data are historical USD/kg lower-bound values "
            "and must not be treated as live market prices.",
            "NFPA and RTECS values are identifiers/hazard snapshots from the "
            "2015-derived source, not a substitute for current safety data.",
            "Alternative names, appearance text, and discoverer text are "
            "free-text source values. They are preserved without name "
            "standardization, translation, or inferred placeholders.",
            "latinName is intentionally null for every element because no "
            "selected pinned source clearly distinguishes Latin names from "
            "alternative names.",
            "The Bowser snapshot is pinned by revision and contributes only "
            "appearance strings; an extra Z=119 placeholder entry is ignored.",
            "No Firebase config, network permission, token, APK code, element "
            "image, or private data is copied into this asset.",
        ],
        "licensingNotes": [
            "Taha Ahmed's DOI record declares CC BY 4.0; retain its "
            "attribution. Upstream compilation provenance is a separate "
            "due-diligence item.",
            "Bowserinator's Periodic-Table-JSON declares CC BY-SA 3.0. The "
            "appearance extraction remains attributed to its pinned source; "
            "preserve attribution/license information and the ShareAlike "
            "terms for adapted material when redistributing it.",
            "Mendeleev is MIT licensed; its copyright and full MIT permission "
            "notice are included in metadata.sources.",
            "PubChem documentation describes PubChem as free to use and "
            "points to NCBI/NLM policies plus per-contributor provenance. "
            "Cite PubChem and individual records.",
            "NIST ASD is Standard Reference Database 78 and is marked "
            "copyright with all rights reserved. The retrieved NIST terms do "
            "not explicitly grant offline redistribution rights; permission "
            "should be confirmed before public distribution.",
        ],
    }
    return {"metadata": metadata, "elements": elements}


def assert_finite_json(value: Any, path: str = "$") -> None:
    if isinstance(value, float) and not math.isfinite(value):
        raise ValueError(f"Non-finite number at {path}")
    if isinstance(value, dict):
        for key, child in value.items():
            assert_finite_json(child, f"{path}.{key}")
    elif isinstance(value, list):
        for index, child in enumerate(value):
            assert_finite_json(child, f"{path}[{index}]")


def validate_document(document: dict[str, Any]) -> None:
    assert_finite_json(document)
    metadata = document["metadata"]
    elements = document["elements"]
    if metadata.get("fieldOrder") != EXPECTED_FIELDS:
        raise ValueError("metadata.fieldOrder does not match the schema")
    if not isinstance(metadata.get("notes"), list) or not metadata["notes"]:
        raise ValueError("metadata.notes must be a non-empty list")
    if (
        not isinstance(metadata.get("licensingNotes"), list)
        or not metadata["licensingNotes"]
    ):
        raise ValueError("metadata.licensingNotes must be a non-empty list")

    sources = metadata.get("sources", [])
    source_ids = [source.get("id") for source in sources]
    if set(source_ids) != SOURCE_IDS or len(source_ids) != len(set(source_ids)):
        raise ValueError("metadata.sources does not match the source registry")
    for source in sources:
        for field in (
            "id",
            "title",
            "url",
            "license",
            "licenseUrl",
            "licenseNote",
            "accessedDate",
        ):
            if not isinstance(source.get(field), str) or not source[field]:
                raise ValueError(f"Source {source.get('id')} lacks required {field}")
        if not source["url"].startswith("https://"):
            raise ValueError(f"Source {source['id']} URL is not HTTPS")
        if not source["licenseUrl"].startswith("https://"):
            raise ValueError(f"Source {source['id']} license URL is not HTTPS")
        if "sha256" in source and not re.fullmatch(
            r"[0-9a-f]{64}", str(source["sha256"])
        ):
            raise ValueError(f"Source {source['id']} has an invalid SHA-256")
    bowser_source = next(
        source
        for source in sources
        if source["id"] == "bowser-periodic-table-json"
    )
    if bowser_source.get("revision") != BOWSER_REVISION:
        raise ValueError("Bowser source revision does not match the pin")
    if bowser_source["url"] != BOWSER_JSON_URL:
        raise ValueError("Bowser source URL does not match the fixed revision")

    field_source_map = metadata.get("fieldSources", {})
    if set(field_source_map) != set(PROPERTY_FIELDS):
        raise ValueError("metadata.fieldSources must cover every property field")
    for field, ids in field_source_map.items():
        if (
            not isinstance(ids, list)
            or any(not isinstance(source_id, str) for source_id in ids)
            or len(ids) != len(set(ids))
            or set(ids) - SOURCE_IDS
        ):
            raise ValueError(f"Invalid fieldSources entry for {field}")

    field_semantics = metadata.get("fieldSemantics", {})
    if set(field_semantics) != set(PROPERTY_FIELDS):
        raise ValueError("metadata.fieldSemantics must cover every property field")
    for field, description in field_semantics.items():
        if not isinstance(description, str) or not description.strip():
            raise ValueError(f"Invalid fieldSemantics entry for {field}")

    if len(elements) != 118:
        raise ValueError(f"Expected 118 elements, got {len(elements)}")
    if [item["atomicNumber"] for item in elements] != list(range(1, 119)):
        raise ValueError("atomicNumber values are not unique and continuous 1..118")
    if len({item["symbol"] for item in elements}) != 118:
        raise ValueError("Element symbols are not unique")
    if len({item["name"] for item in elements}) != 118:
        raise ValueError("Element names are not unique")

    for item in elements:
        atomic_number = item["atomicNumber"]
        if list(item) != EXPECTED_FIELDS:
            raise ValueError(f"Unexpected field order/set for Z={atomic_number}")

        for field in NUMERIC_OR_NULL_FIELDS:
            value = item[field]
            if value is not None and (
                isinstance(value, bool)
                or not isinstance(value, (int, float))
                or not math.isfinite(float(value))
            ):
                raise ValueError(f"Z={atomic_number} {field} must be finite numeric/null")
        for field in INTEGER_OR_NULL_FIELDS:
            value = item[field]
            if value is not None and (
                isinstance(value, bool) or not isinstance(value, int)
            ):
                raise ValueError(f"Z={atomic_number} {field} must be integer/null")
        for field in STRING_OR_NULL_FIELDS:
            value = item[field]
            if value is not None and (not isinstance(value, str) or not value.strip()):
                raise ValueError(f"Z={atomic_number} {field} must be non-empty string/null")

        alternative_names = item["alternativeNames"]
        if alternative_names is not None:
            if not isinstance(alternative_names, list) or not alternative_names:
                raise ValueError(
                    f"Z={atomic_number} alternativeNames must be non-empty list/null"
                )
            if any(
                not isinstance(name, str) or not name.strip()
                for name in alternative_names
            ):
                raise ValueError(
                    f"Z={atomic_number} alternativeNames has an invalid value"
                )
            if len(alternative_names) != len(set(alternative_names)):
                raise ValueError(
                    f"Z={atomic_number} alternativeNames has duplicates"
                )

        cas_number = item["casNumber"]
        if cas_number is not None and not cas_checksum_is_valid(cas_number):
            raise ValueError(f"Z={atomic_number} has an invalid CAS number")
        dot_hazard_class = item["dotHazardClass"]
        if dot_hazard_class is not None and not DOT_HAZARD_CLASS_PATTERN.fullmatch(
            dot_hazard_class
        ):
            raise ValueError(
                f"Z={atomic_number} has an invalid DOT hazard class"
            )
        if item["latinName"] is not None:
            raise ValueError(f"Z={atomic_number} latinName must be null")

        lines = item["emissionLinesNm"]
        if lines is not None:
            if not isinstance(lines, list) or not 1 <= len(lines) <= 12:
                raise ValueError(f"Z={atomic_number} emissionLinesNm has invalid shape")
            if lines != sorted(lines) or len(lines) != len(set(lines)):
                raise ValueError(f"Z={atomic_number} emissionLinesNm is not sorted/unique")
            for wavelength in lines:
                if (
                    isinstance(wavelength, bool)
                    or not isinstance(wavelength, (int, float))
                    or not math.isfinite(float(wavelength))
                    or not 380.0 <= float(wavelength) <= 780.0
                ):
                    raise ValueError(
                        f"Z={atomic_number} has invalid emission wavelength"
                    )

        if item["emissionLinesNm"] and not item["emissionSpectrumSource"]:
            raise ValueError(f"Z={atomic_number} has lines but no spectrum source")
        if not item["emissionLinesNm"] and item["emissionSpectrumSource"] is not None:
            raise ValueError(f"Z={atomic_number} has a source but no emission lines")
        if not item["emissionSpectrumNote"]:
            raise ValueError(f"Z={atomic_number} lacks an emission-spectrum note")

        valence = item["valenceElectrons"]
        if valence is not None and valence < 0:
            raise ValueError(f"Z={atomic_number} has negative valence electrons")
        cid = item["pubchemCid"]
        if cid is not None and cid <= 0:
            raise ValueError(f"Z={atomic_number} has invalid PubChem CID")
        for field in ("nfpaHealth", "nfpaFlammability", "nfpaInstability"):
            rating = item[field]
            if rating is not None and not 0 <= rating <= 4:
                raise ValueError(f"Z={atomic_number} {field} outside 0..4")
        special = item["nfpaSpecial"]
        if special is not None and special not in {"W", "OX", "SA"}:
            raise ValueError(f"Z={atomic_number} has invalid NFPA special code")
        if not isinstance(item["radioactive"], bool):
            raise ValueError(f"Z={atomic_number} radioactive must be boolean")
        if (item["halfLife"] is None) != (item["halfLifeSeconds"] is None):
            raise ValueError(f"Z={atomic_number} half-life fields disagree")
        if item["halfLifeSeconds"] is not None and item["halfLifeSeconds"] <= 0:
            raise ValueError(f"Z={atomic_number} halfLifeSeconds must be positive")
        if item["halfLife"] is not None and " " not in item["halfLife"]:
            raise ValueError(f"Z={atomic_number} halfLife lacks a unit")
        for field in ("electricalConductivity", "resistivity"):
            value = item[field]
            if value is not None and value < 0:
                raise ValueError(f"Z={atomic_number} {field} must be non-negative")
        for field in (
            "superconductingPoint",
            "curiePoint",
            "neelPoint",
            "criticalTemperature",
            "criticalPressure",
            "autoignitionPoint",
            "flashPoint",
        ):
            value = item[field]
            if value is not None and value <= 0:
                raise ValueError(f"Z={atomic_number} {field} must be positive")
        if item["costPer100g"] is not None and "USD/100 g" not in item["costPer100g"]:
            raise ValueError(f"Z={atomic_number} costPer100g lacks unit")
        for field in (
            "magneticSusceptibilityVolume",
            "magneticSusceptibilityMass",
            "magneticSusceptibilityMolar",
            "liquidDensity",
            "molarVolume",
            "universeAbundance",
            "solarAbundance",
            "crustAbundance",
            "oceanAbundance",
            "meteoriteAbundance",
            "humanAbundance",
        ):
            value = item[field]
            if value is not None and " " not in value:
                raise ValueError(f"Z={atomic_number} {field} lacks a unit")

        if not isinstance(item["predictionFlags"], list):
            raise ValueError(f"Z={atomic_number} predictionFlags must be a list")
        if len(item["predictionFlags"]) != len(set(item["predictionFlags"])):
            raise ValueError(f"Z={atomic_number} predictionFlags has duplicates")
        if set(item["predictionFlags"]) - set(EXPECTED_FIELDS):
            raise ValueError(f"Z={atomic_number} predictionFlags references unknown field")

        ids = item["sourceIds"]
        if not isinstance(ids, list) or not ids:
            raise ValueError(f"Z={atomic_number} sourceIds must be a non-empty list")
        if len(ids) != len(set(ids)):
            raise ValueError(f"Z={atomic_number} sourceIds has duplicates")
        if set(ids) - SOURCE_IDS:
            raise ValueError(f"Z={atomic_number} references an unknown source")
        if (item["appearance"] is not None) != (
            "bowser-periodic-table-json" in ids
        ):
            raise ValueError(
                f"Z={atomic_number} Bowser source provenance disagrees with appearance"
            )

        for field in PROPERTY_FIELDS:
            if item[field] is None:
                continue
            expected_ids = set(field_source_map[field])
            if not expected_ids.intersection(ids):
                raise ValueError(
                    f"Z={atomic_number} {field} has no contributing source id"
                )


def coverage(document: dict[str, Any]) -> dict[str, dict[str, Any]]:
    result: dict[str, dict[str, Any]] = {}
    for field in PROPERTY_FIELDS:
        populated = 0
        for item in document["elements"]:
            value = item[field]
            if value is None:
                continue
            if isinstance(value, list) and not value:
                continue
            populated += 1
        result[field] = {
            "count": populated,
            "of": 118,
            "percent": round(populated * 100.0 / 118.0, 2),
        }
    return result


def main() -> int:
    args = parse_args()
    cache = args.cache_dir.resolve()
    cache.mkdir(parents=True, exist_ok=True)

    taha_path = cache / "taha-periodic-table.csv"
    bowser_path = (
        cache / f"bowser-periodic-table-{BOWSER_REVISION}.json"
    )
    mendeleev_path = cache / "mendeleev-elements.db"
    pubchem_cache = cache / "pubchem-element-cids.json"

    print(f"source Taha CSV -> {taha_path}", file=sys.stderr)
    taha_data = download_snapshot(TAHA_CSV_URL, taha_path, args.force_download)
    print(f"source Bowser JSON -> {bowser_path}", file=sys.stderr)
    bowser_data = download_snapshot(
        BOWSER_JSON_URL,
        bowser_path,
        args.force_download,
    )
    print(f"source Mendeleev DB -> {mendeleev_path}", file=sys.stderr)
    mendeleev_data = download_snapshot(
        MENDELEEV_DB_URL,
        mendeleev_path,
        args.force_download,
    )

    taha_rows = load_taha_rows(taha_data)
    bowser_rows = load_bowser_rows(bowser_data)
    mendeleev_rows = load_mendeleev(mendeleev_path)
    pubchem_cids = fetch_pubchem_cids(
        taha_rows,
        pubchem_cache,
        args.force_download,
        args.workers,
    )

    current_symbols = {
        int(row["Atomic_Number"]): RENAME.get(
            int(row["Atomic_Number"]),
            (None, row["Symbol"]),
        )[1]
        for row in taha_rows
    }
    nist_rows: dict[int, list[float]] = {}
    with concurrent.futures.ThreadPoolExecutor(
        max_workers=max(1, args.workers)
    ) as executor:
        futures = {
            executor.submit(
                fetch_nist_lines,
                atomic_number,
                current_symbols[atomic_number],
                cache,
                args.force_download,
            ): atomic_number
            for atomic_number in range(1, 119)
        }
        for future in concurrent.futures.as_completed(futures):
            atomic_number = futures[future]
            lines, _url = future.result()
            nist_rows[atomic_number] = lines
            print(
                f"NIST Z={atomic_number:03d} "
                f"{current_symbols[atomic_number]}: {len(lines)} lines",
                file=sys.stderr,
            )

    sources = source_definitions(
        sha256_bytes(taha_data),
        sha256_bytes(bowser_data),
        sha256_bytes(mendeleev_data),
    )
    document = build_document(
        taha_rows,
        bowser_rows,
        pubchem_cids,
        mendeleev_rows,
        nist_rows,
        sources,
    )
    validate_document(document)

    DEFAULT_OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with DEFAULT_OUTPUT.open("w", encoding="utf-8", newline="\n") as output:
        json.dump(document, output, ensure_ascii=True, indent=2, allow_nan=False)
        output.write("\n")

    with DEFAULT_OUTPUT.open("r", encoding="utf-8") as source:
        reparsed = json.load(source)
    validate_document(reparsed)

    report = {
        "validation": "ok",
        "output": str(DEFAULT_OUTPUT),
        "sha256": sha256_bytes(DEFAULT_OUTPUT.read_bytes()),
        "elementCount": len(document["elements"]),
        "atomicNumbers": "1..118 continuous and unique",
        "coverage": coverage(document),
    }
    print(json.dumps(report, ensure_ascii=True, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
