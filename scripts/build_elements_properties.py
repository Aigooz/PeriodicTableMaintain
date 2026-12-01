#!/usr/bin/env python3
"""Build the offline element-property supplement used by the detail screen.

The app consumes only the generated JSON. This script is the network-enabled
build step and uses public, traceable sources:

* PubChem PUG REST/PUG View
* Mendeleev element database (MIT)
* ASE reference-state crystal data (LGPL-2.1-or-later)
* Wikimedia Commons image URLs and per-file attribution

Run from any directory:

    python scripts/build_elements_properties.py

Use ``--force-download`` to refresh cached upstream snapshots.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import io
import json
import math
import re
import sqlite3
import sys
import tempfile
import urllib.request
from datetime import date
from pathlib import Path
from typing import Any


PROJECT_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUTPUT = PROJECT_ROOT / "app/src/main/assets/elements_properties.json"
DEFAULT_CACHE = Path(tempfile.gettempdir()) / "PeriodicTableMaintain-property-sources"

PUB_CHEM_PERIODIC_TABLE_URL = (
    "https://pubchem.ncbi.nlm.nih.gov/rest/pug/periodictable/JSON"
)
PUB_CHEM_PUG_VIEW_URL = (
    "https://pubchem.ncbi.nlm.nih.gov/rest/pug_view/data/element/{atomicNumber}/JSON"
)
PUB_CHEM_TERMS_URL = "https://pubchem.ncbi.nlm.nih.gov/docs/terms-of-use"
MENDELEEV_DB_URL = (
    "https://raw.githubusercontent.com/lmmentel/mendeleev/master/"
    "mendeleev/elements.db"
)
MENDELEEV_REPOSITORY_URL = "https://github.com/lmmentel/mendeleev"
ASE_REFERENCE_STATES_URL = (
    "https://gitlab.com/ase/ase/-/raw/master/ase/data/__init__.py"
)
ASE_REPOSITORY_URL = "https://gitlab.com/ase/ase"
TAHA_COMMIT = "7a5bde3f0227a6eed341d99788eb2decfdcde320"
TAHA_CSV_URL = (
    "https://raw.githubusercontent.com/keegandonley/hypothesis/"
    f"{TAHA_COMMIT}/scripts/datasets/sources/periodic_table.csv"
)
TAHA_DOI_URL = "https://doi.org/10.6084/m9.figshare.1295585.v1"
TAHA_LICENSE_URL = "https://creativecommons.org/licenses/by/4.0/"
BOWSER_IMAGE_INDEX_URL = (
    "https://raw.githubusercontent.com/Bowserinator/Periodic-Table-JSON/"
    "master/PeriodicTableJSON.json"
)
WIKIMEDIA_COMMONS_URL = "https://commons.wikimedia.org/"
WIKIPEDIA_GRAPHITE_URL = "https://en.wikipedia.org/wiki/Graphite"
WIKIPEDIA_SPACE_GROUPS_URL = "https://en.wikipedia.org/wiki/List_of_space_groups"

SOURCE_FILES = {
    PUB_CHEM_PERIODIC_TABLE_URL: "pubchem-periodictable.json",
    MENDELEEV_DB_URL: "mendeleev-elements.db",
    ASE_REFERENCE_STATES_URL: "ase-data-init.py",
    TAHA_CSV_URL: "taha-periodic-table.csv",
    BOWSER_IMAGE_INDEX_URL: "bowser-periodic-table.json",
}

SOURCES = [
    {
        "id": "pubchem-pug-periodictable",
        "title": "PubChem PUG REST Periodic Table",
        "url": PUB_CHEM_PERIODIC_TABLE_URL,
        "license": f"PubChem Terms of Use: {PUB_CHEM_TERMS_URL}",
    },
    {
        "id": "pubchem-pug-view",
        "title": "PubChem PUG View per-element records (URL template)",
        "url": PUB_CHEM_PUG_VIEW_URL,
        "license": f"PubChem Terms of Use: {PUB_CHEM_TERMS_URL}",
    },
    {
        "id": "mendeleev-elements-db",
        "title": "Mendeleev open element database; embedded citations include "
        "CRC Handbook, Slater 1964, and Cordero 2008",
        "url": MENDELEEV_DB_URL,
        "license": f"MIT; repository: {MENDELEEV_REPOSITORY_URL}",
    },
    {
        "id": "taha-elements-ccby",
        "title": "Properties of the elements (Taha Ahmed, pinned CSV snapshot "
        "archived at a GitHub commit)",
        "url": TAHA_CSV_URL,
        "doi": TAHA_DOI_URL,
        "license": f"CC BY 4.0: {TAHA_LICENSE_URL}",
    },
    {
        "id": "ase-reference-states",
        "title": "ASE elemental reference crystal states and ground-state magnetic moments",
        "url": ASE_REFERENCE_STATES_URL,
        "license": f"LGPL-2.1-or-later; repository: {ASE_REPOSITORY_URL}",
    },
    {
        "id": "wikimedia-commons-images",
        "title": "Public element-image URLs and per-file attribution "
        "(Wikimedia Commons and image museum)",
        "url": WIKIMEDIA_COMMONS_URL,
        "license": "Mixed per-file CC BY, CC BY-SA, public domain, or GFDL; "
        "the exact terms are retained in imageAttribution",
    },
    {
        "id": "bowser-image-index",
        "title": "Periodic-Table-JSON image metadata index (attribution retained verbatim)",
        "url": BOWSER_IMAGE_INDEX_URL,
        "license": "Index only; image licenses are the per-file Commons terms "
        "retained in imageAttribution",
    },
    {
        "id": "wikipedia-graphite",
        "title": "Graphite: standard-state allotrope, space group, and lattice parameters",
        "url": WIKIPEDIA_GRAPHITE_URL,
        "license": "CC BY-SA 4.0",
    },
    {
        "id": "wikipedia-space-groups",
        "title": "List of space groups: conventional symbols and numbers",
        "url": WIKIPEDIA_SPACE_GROUPS_URL,
        "license": "CC BY-SA 4.0",
    },
]
SOURCE_IDS = {source["id"] for source in SOURCES}

CORE_FIELDS = [
    "atomicNumber",
    "crystalSystem",
    "structureType",
    "spaceGroup",
    "spaceGroupNumber",
    "latticeParameters",
    "axisRatio",
    "debyeTemperature",
    "atomicRadiusPm",
    "atomicRadiusType",
    "covalentRadiusPm",
    "vanDerWaalsRadiusPm",
    "oxidationStates",
    "firstIonizationEv",
    "electronAffinityEv",
    "naturalAbundance",
    "magneticOrdering",
    "thermalConductivity",
    "molarHeatCapacity",
    "specificHeat",
    "fusionHeat",
    "vaporizationHeat",
    "thermalExpansion",
    "structureNote",
]
EXTENSION_FIELDS = [
    "standardState",
    "latticeParameterPm",
    "imageUrl",
    "imageTitle",
    "imageAttribution",
    "groundStateMagneticMomentBm",
    "predictionFlags",
    "sourceIds",
]
ELEMENT_FIELDS = CORE_FIELDS + EXTENSION_FIELDS

CRYSTAL_SYSTEMS = {
    "bcc": "cubic",
    "fcc": "cubic",
    "diamond": "cubic",
    "sc": "cubic",
    "cubic": "cubic",
    "hcp": "hexagonal",
    "bct": "tetragonal",
    "tetragonal": "tetragonal",
    "orthorhombic": "orthorhombic",
    "rhombohedral": "trigonal",
    "monoclinic": "monoclinic",
}
STRUCTURE_LABELS = {
    "bcc": "body-centered cubic (bcc)",
    "fcc": "face-centered cubic (fcc)",
    "diamond": "diamond cubic",
    "sc": "simple cubic (sc)",
    "cubic": "cubic (source does not specify a unique prototype)",
    "hcp": "hexagonal close-packed (hcp)",
    "bct": "body-centered tetragonal (bct)",
    "tetragonal": "tetragonal",
    "orthorhombic": "orthorhombic",
    "rhombohedral": "rhombohedral lattice",
    "monoclinic": "monoclinic",
}
SIMPLE_SPACE_GROUPS = {
    "bcc": "Im-3m (No. 229)",
    "fcc": "Fm-3m (No. 225)",
    "diamond": "Fd-3m (No. 227)",
    "sc": "Pm-3m (No. 221)",
}
CRYSTAL_SYSTEM_NAMES = {
    "HEX": "hexagonal",
    "FCC": "cubic",
    "BCC": "cubic",
    "DIA": "cubic",
    "CUB": "cubic",
    "SC": "cubic",
    "ORC": "orthorhombic",
    "RHL": "trigonal",
    "TET": "tetragonal",
    "MCL": "monoclinic",
}
STRUCTURE_TYPE_NAMES = {
    "HEX": "hexagonal lattice (source does not specify hcp)",
    "FCC": "face-centered cubic (fcc)",
    "BCC": "body-centered cubic (bcc)",
    "DIA": "diamond cubic",
    "CUB": "cubic (source does not specify a unique prototype)",
    "SC": "simple cubic (sc)",
    "ORC": "orthorhombic",
    "RHL": "rhombohedral lattice",
    "TET": "tetragonal",
    "MCL": "monoclinic",
}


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
        help="Replace all cached upstream snapshots with fresh downloads.",
    )
    return parser.parse_args()


def download_snapshot(url: str, destination: Path, force: bool) -> None:
    if destination.exists() and destination.stat().st_size > 0 and not force:
        return

    destination.parent.mkdir(parents=True, exist_ok=True)
    temporary = destination.with_name(destination.name + ".part")
    request = urllib.request.Request(
        url,
        headers={
            "User-Agent": "PeriodicTableMaintain-property-builder/1.0",
            "Accept": "*/*",
        },
    )
    with urllib.request.urlopen(request, timeout=180) as response:
        with temporary.open("wb") as output:
            while chunk := response.read(1024 * 128):
                output.write(chunk)
    temporary.replace(destination)


def load_json(path: Path) -> Any:
    with path.open("r", encoding="utf-8") as source:
        return json.load(source)


def finite_float(value: Any) -> float | None:
    if value is None:
        return None
    try:
        parsed = float(value)
    except (TypeError, ValueError):
        return None
    return parsed if math.isfinite(parsed) else None


def clean_string(value: Any) -> str | None:
    if value is None:
        return None
    text = str(value).strip()
    return text or None


def compact_number(value: float) -> str:
    return f"{value:.6g}"


def normalize_oxidation_states(value: Any) -> str | None:
    text = clean_string(value)
    if not text:
        return None
    parts = [part.strip() for part in re.split(r",\s*", text) if part.strip()]
    normalized: list[str] = []
    for part in parts:
        if re.fullmatch(r"\d+", part) and int(part) > 0:
            normalized.append("+" + part)
        else:
            normalized.append(part)
    return ", ".join(normalized)


def normalize_space_group(name: Any) -> str | None:
    text = clean_string(name)
    if not text:
        return None
    return re.sub(r"_\s*\n\s*", "-", text)


def parse_taha_crystal_rows(path: Path) -> dict[int, dict[str, Any]]:
    text = path.read_text(encoding="utf-8-sig")
    rows = list(csv.DictReader(io.StringIO(text)))
    if len(rows) != 118:
        raise ValueError(f"Expected 118 Taha rows, got {len(rows)}")
    if [int(row["Atomic_Number"]) for row in rows] != list(range(1, 119)):
        raise ValueError("Taha rows are not ordered by atomic number 1..118")
    result: dict[int, dict[str, Any]] = {}
    for row in rows:
        atomic_number = int(row["Atomic_Number"])
        raw_number = clean_string(row["Space_Group_Number"])
        if raw_number is not None and not raw_number.isdigit():
            raise ValueError(
                f"Invalid Taha space-group number for Z={atomic_number}: {raw_number!r}"
            )
        result[atomic_number] = {
            "spaceGroup": normalize_space_group(row["Space_Group_Name"]),
            "spaceGroupNumber": int(raw_number) if raw_number is not None else None,
            "thermalExpansion": property_with_unit(
                row["Thermal_Expansion"],
                "1/K",
            ),
        }
    if {
        atomic_number
        for atomic_number, row in result.items()
        if (row["spaceGroup"] is None) != (row["spaceGroupNumber"] is None)
    }:
        raise ValueError("Taha space-group name/number pairs are incomplete")
    return result


def parse_pubchem(path: Path) -> dict[int, dict[str, Any]]:
    root = load_json(path)
    columns = root["Table"]["Columns"]["Column"]
    result: dict[int, dict[str, Any]] = {}
    for row in root["Table"]["Row"]:
        item = dict(zip(columns, row["Cell"], strict=True))
        atomic_number = int(item["AtomicNumber"])
        result[atomic_number] = item
    if set(result) != set(range(1, 119)):
        raise ValueError("PubChem periodic table does not contain exactly atomic numbers 1..118")
    return result


def parse_image_index(path: Path) -> dict[int, dict[str, Any]]:
    root = load_json(path)
    result: dict[int, dict[str, Any]] = {}
    for item in root["elements"]:
        atomic_number = int(item["number"])
        if 1 <= atomic_number <= 118:
            result[atomic_number] = item.get("image") or {}
    return result


def parse_pug_view_oxidation_prediction(path: Path) -> bool:
    root = load_json(path)
    stack: list[Any] = [root.get("Record", {}).get("Section", [])]
    while stack:
        value = stack.pop()
        if isinstance(value, list):
            stack.extend(value)
            continue
        if not isinstance(value, dict):
            continue
        if value.get("TOCHeading") == "Oxidation States":
            texts: list[str] = []
            for information in value.get("Information", []):
                markup = information.get("Value", {}).get("StringWithMarkup", [])
                texts.extend(item.get("String", "") for item in markup)
            return "predict" in " ".join(texts).lower()
        stack.extend(value.get("Section", []))
    return False


def matching_slice(text: str, marker: str, opening: str, closing: str) -> str:
    marker_at = text.index(marker)
    start = text.index(opening, marker_at)
    depth = 0
    for index in range(start, len(text)):
        character = text[index]
        if character == opening:
            depth += 1
        elif character == closing:
            depth -= 1
            if depth == 0:
                return text[start + 1 : index]
    raise ValueError(f"Unclosed source block after {marker}")


def split_python_dict_entries(body: str) -> list[str | None]:
    entries: list[str | None] = []
    current: list[str] = []
    depth = 0
    for raw_line in body.splitlines():
        stripped = raw_line.strip()
        if not current:
            if not stripped or stripped.startswith("#"):
                continue
            if stripped.startswith("None"):
                entries.append(None)
                continue
            if not stripped.startswith("{"):
                raise ValueError(f"Unexpected ASE entry start: {stripped[:80]}")
            current = [raw_line]
            depth = raw_line.count("{") - raw_line.count("}")
        else:
            current.append(raw_line)
            depth += raw_line.count("{") - raw_line.count("}")
        if current and depth == 0:
            entries.append("\n".join(current))
            current = []
    if current:
        raise ValueError("Unclosed dictionary in ASE reference_states")
    return entries


def parse_ase_reference_states(path: Path) -> dict[int, dict[str, Any] | None]:
    text = path.read_text(encoding="utf-8")
    body = matching_slice(text, "reference_states = [", "[", "]")
    entries = split_python_dict_entries(body)
    if len(entries) != 119:
        raise ValueError(f"Expected 119 ASE reference-state entries, got {len(entries)}")

    parsed: dict[int, dict[str, Any] | None] = {}
    for atomic_number, entry in enumerate(entries[1:119], start=1):
        if entry is None:
            parsed[atomic_number] = None
            continue
        symmetry_match = re.search(r"'symmetry'\s*:\s*'([^']+)'", entry)
        if not symmetry_match:
            parsed[atomic_number] = None
            continue
        a_match = re.search(r"'a'\s*:\s*([0-9]+(?:\.[0-9]+)?)", entry)
        over_a_match = re.search(
            r"'c/a'\s*:\s*([0-9]+(?:\.[0-9]+)?)",
            entry,
        )
        parsed[atomic_number] = {
            "symmetry": symmetry_match.group(1),
            "aAngstrom": float(a_match.group(1)) if a_match else None,
            "cOverA": float(over_a_match.group(1)) if over_a_match else None,
        }
    return parsed


def parse_ase_magnetic_moments(path: Path) -> dict[int, float | None]:
    text = path.read_text(encoding="utf-8")
    body = matching_slice(
        text,
        "ground_state_magnetic_moments = np.array(",
        "[",
        "]",
    )
    tokens: list[str] = []
    for raw_line in body.splitlines():
        content = raw_line.split("#", 1)[0].strip().rstrip(",").strip()
        if content:
            tokens.append(content)
    if len(tokens) != 104:
        raise ValueError(f"Expected 104 ASE magnetic moments, got {len(tokens)}")
    result: dict[int, float | None] = {}
    for atomic_number, token in enumerate(tokens[1:104], start=1):
        result[atomic_number] = None if token == "np.nan" else float(token)
    return result


def load_mendeleev(path: Path) -> dict[int, dict[str, Any]]:
    uri = f"file:{path.as_posix()}?mode=ro"
    connection = sqlite3.connect(uri, uri=True)
    connection.row_factory = sqlite3.Row
    query = """
        SELECT
            atomic_number,
            atomic_radius,
            covalent_radius_cordero,
            vdw_radius,
            lattice_structure,
            lattice_constant,
            fusion_heat,
            evaporation_heat,
            specific_heat_capacity,
            thermal_conductivity,
            molar_heat_capacity,
            abundance_crust,
            abundance_sea
        FROM elements
        WHERE atomic_number BETWEEN 1 AND 118
        ORDER BY atomic_number
    """
    try:
        rows = connection.execute(query).fetchall()
    finally:
        connection.close()
    result = {int(row["atomic_number"]): dict(row) for row in rows}
    if set(result) != set(range(1, 119)):
        raise ValueError("Mendeleev database does not contain exactly atomic numbers 1..118")
    return result


def atomic_radius(mendeleev: dict[str, Any]) -> tuple[int | None, str | None]:
    choices = [
        ("empirical (Slater 1964)", mendeleev["atomic_radius"]),
        ("covalent (Cordero 2008)", mendeleev["covalent_radius_cordero"]),
        ("van der Waals (CRC)", mendeleev["vdw_radius"]),
    ]
    for label, raw_value in choices:
        value = finite_float(raw_value)
        if value is not None and value > 0:
            return int(round(value)), label
    return None, None


def abundance_note(mendeleev: dict[str, Any]) -> str | None:
    crust = finite_float(mendeleev["abundance_crust"])
    ocean = finite_float(mendeleev["abundance_sea"])
    entries: list[str] = []
    if crust is not None:
        entries.append(f"crust {compact_number(crust)} mg/kg")
    if ocean is not None:
        entries.append(f"ocean {compact_number(ocean)} mg/L")
    return "; ".join(entries) or None


def property_with_unit(value: Any, unit: str) -> str | None:
    parsed = finite_float(value)
    if parsed is None:
        return None
    return f"{compact_number(parsed)} {unit}"


def crystal_fields(
    atomic_number: int,
    pubchem: dict[str, Any],
    ase: dict[str, Any] | None,
    taha: dict[str, Any],
    mendeleev: dict[str, Any],
) -> dict[str, Any]:
    standard_state = clean_string(pubchem["StandardState"])
    state_lower = (standard_state or "").lower()
    non_solid_state = (
        state_lower in {"gas", "liquid"}
        or state_lower.startswith("expected to be a gas")
        or state_lower.startswith("expected to be a liquid")
    )

    symmetry = clean_string(ase["symmetry"]) if ase is not None else None
    ase_system = CRYSTAL_SYSTEMS.get(symmetry) if symmetry is not None else None
    ase_structure = STRUCTURE_LABELS.get(symmetry) if symmetry is not None else None
    mendeleev_code = clean_string(mendeleev["lattice_structure"])
    mendeleev_system = (
        CRYSTAL_SYSTEM_NAMES.get(mendeleev_code) if mendeleev_code is not None else None
    )
    mendeleev_structure = (
        STRUCTURE_TYPE_NAMES.get(mendeleev_code) if mendeleev_code is not None else None
    )

    taha_number = taha.get("spaceGroupNumber")
    taha_system = None
    if isinstance(taha_number, int) and 1 <= taha_number <= 230:
        if taha_number <= 2:
            taha_system = "triclinic"
        elif taha_number <= 15:
            taha_system = "monoclinic"
        elif taha_number <= 74:
            taha_system = "orthorhombic"
        elif taha_number <= 142:
            taha_system = "tetragonal"
        elif taha_number <= 167:
            taha_system = "trigonal"
        elif taha_number <= 194:
            taha_system = "hexagonal"
        else:
            taha_system = "cubic"

    crystal_system = taha_system or ase_system or mendeleev_system
    a_angstrom = None
    c_over_a = None
    if ase is not None:
        a_angstrom = finite_float(ase["aAngstrom"])
        c_over_a = finite_float(ase["cOverA"])
    if a_angstrom is None:
        a_angstrom = finite_float(mendeleev["lattice_constant"])

    lattice_parameter_pm = (
        round(a_angstrom * 100.0, 2)
        if a_angstrom is not None and a_angstrom > 0
        else None
    )
    axis_ratio = compact_number(c_over_a) if c_over_a is not None else None
    lattice_parameters = (
        f"a = {compact_number(lattice_parameter_pm)} pm"
        if lattice_parameter_pm is not None
        else None
    )
    if (
        lattice_parameter_pm is not None
        and a_angstrom is not None
        and c_over_a is not None
        and c_over_a > 0
    ):
        c_parameter_pm = a_angstrom * c_over_a * 100.0
        lattice_parameters = (
            f"a = {compact_number(lattice_parameter_pm)} pm; "
            f"c = {compact_number(c_parameter_pm)} pm"
        )

    if atomic_number == 6:
        crystal_system = "hexagonal"
        structure_type = "graphite (standard-state allotrope)"
        space_group = "P6_3/mmc (No. 194)"
        space_group_number = 194
        lattice_parameter_pm = 245.6
        lattice_parameters = "a = 245.6 pm; c = 670.8 pm"
        axis_ratio = None
    else:
        if atomic_number == 15:
            structure_type = (
                "allotrope-dependent reference phase; source reports a "
                "triclinic P-1 structure"
            )
        elif atomic_number in {34, 52}:
            structure_type = "trigonal chain structure (allotrope-dependent)"
        elif ase_structure is not None and (
            crystal_system is None or ase_system == crystal_system
        ):
            structure_type = ase_structure
        elif mendeleev_structure is not None and (
            crystal_system is None or mendeleev_system == crystal_system
        ):
            structure_type = mendeleev_structure
        elif crystal_system is not None:
            structure_type = f"{crystal_system} (source-reported reference phase)"
        else:
            structure_type = None

        space_group_number = taha_number
        if isinstance(taha_number, int):
            taha_name = clean_string(taha.get("spaceGroup"))
            space_group = (
                f"{taha_name} (No. {taha_number})"
                if taha_name is not None
                else f"No. {taha_number}"
            )
        elif symmetry in SIMPLE_SPACE_GROUPS:
            space_group = SIMPLE_SPACE_GROUPS[symmetry]
            space_group_number = int(
                re.search(r"\(No\.\s*(\d+)\)", space_group).group(1)
            )
        elif symmetry == "hcp" and c_over_a is not None and 1.50 <= c_over_a <= 1.90:
            space_group = "P6_3/mmc (No. 194)"
            space_group_number = 194
        else:
            space_group = None
            space_group_number = None

    has_crystal_data = any(
        value is not None
        for value in (
            crystal_system,
            structure_type,
            space_group,
            space_group_number,
            lattice_parameter_pm,
        )
    )
    if not has_crystal_data:
        if state_lower.startswith("expected to be a solid"):
            structure_note = (
                "Standard state is predicted to be solid; crystal data are unknown "
                "from the selected sources and are not inferred."
            )
        elif state_lower.startswith("expected to be a gas"):
            structure_note = (
                "Standard state is predicted to be gaseous; no solid-phase "
                "crystal data are available from the selected sources."
            )
        elif state_lower == "liquid":
            structure_note = (
                "The element is liquid at standard state, and no solid-phase "
                "crystal data are available from the selected sources."
            )
        else:
            structure_note = (
                "Crystal data are absent from the selected sources and are not inferred."
            )
        return {
            "crystalSystem": None,
            "structureType": None,
            "spaceGroup": None,
            "spaceGroupNumber": None,
            "latticeParameters": None,
            "latticeParameterPm": None,
            "axisRatio": None,
            "debyeTemperature": None,
            "structureNote": structure_note,
            "_usesAse": False,
            "_usesTaha": False,
            "_usesMendeleev": False,
        }

    notes: list[str] = []
    if non_solid_state:
        notes.append(
            "The standard-state phase is not solid; these fields describe a "
            "low-temperature solid-phase reference and must not be read as the "
            "ambient standard-state lattice."
        )
    if crystal_system in {"orthorhombic", "tetragonal", "trigonal", "monoclinic", "triclinic"}:
        notes.append(
            "For non-cubic cells, latticeParameters lists only the axes supplied "
            "by the selected source; omitted axes and angles are not inferred."
        )
    if atomic_number == 15:
        notes.append(
            "Solid phosphorus is allotrope-dependent; the selected source reports "
            "a triclinic P-1 reference phase, not a unique standard-state structure."
        )
    elif atomic_number in {34, 52}:
        notes.append(
            "Selenium and tellurium have allotrope-dependent chain structures; "
            "the selected source reports a trigonal reference phase."
        )
    elif atomic_number == 6:
        notes.append(
            "Graphite is used for the standard-state allotrope. Diamond is not substituted."
        )
    if not notes:
        notes.append(
            "Fields describe the selected source-reported representative solid phase; "
            "allotrope, temperature, and pressure can change the crystal structure."
        )

    ase_lattice = finite_float(ase["aAngstrom"]) if ase is not None else None
    uses_ase = (
        ase_lattice is not None
        and lattice_parameter_pm is not None
        and abs(lattice_parameter_pm - round(ase_lattice * 100.0, 2)) < 0.01
    )
    if taha_number is None and ase_system is not None and crystal_system == ase_system:
        uses_ase = True
    if ase_structure is not None and structure_type == ase_structure:
        uses_ase = True
    uses_mendeleev = (
        a_angstrom is not None
        and lattice_parameter_pm is not None
        and not (
            ase_lattice is not None
            and abs(a_angstrom - ase_lattice) < 1e-12
        )
    )
    if (
        taha_number is None
        and ase_system is None
        and mendeleev_system is not None
        and crystal_system == mendeleev_system
    ):
        uses_mendeleev = True
    if mendeleev_structure is not None and structure_type == mendeleev_structure:
        uses_mendeleev = True

    return {
        "crystalSystem": crystal_system,
        "structureType": structure_type,
        "spaceGroup": space_group,
        "spaceGroupNumber": space_group_number,
        "latticeParameters": lattice_parameters,
        "latticeParameterPm": lattice_parameter_pm,
        "axisRatio": axis_ratio,
        "debyeTemperature": None,
        "structureNote": " ".join(notes),
        "_usesAse": uses_ase,
        "_usesTaha": taha_number is not None,
        "_usesMendeleev": uses_mendeleev,
    }


def build_document(
    pubchem_rows: dict[int, dict[str, Any]],
    image_rows: dict[int, dict[str, Any]],
    ase_rows: dict[int, dict[str, Any] | None],
    magnetic_moments: dict[int, float | None],
    mendeleev_rows: dict[int, dict[str, Any]],
    taha_rows: dict[int, dict[str, Any]],
    pug_oxidation_predictions: dict[int, bool],
) -> dict[str, Any]:
    elements: list[dict[str, Any]] = []
    for atomic_number in range(1, 119):
        pubchem = pubchem_rows[atomic_number]
        mendeleev = mendeleev_rows[atomic_number]
        taha = taha_rows[atomic_number]
        ase = ase_rows.get(atomic_number)
        source_ids: list[str] = ["pubchem-pug-periodictable"]

        radius_value, radius_type = atomic_radius(mendeleev)
        thermal = property_with_unit(
            mendeleev["thermal_conductivity"],
            "W/(m K)",
        )
        if atomic_number == 6 and thermal:
            thermal += " (source scalar; graphite is strongly anisotropic)"
        molar_heat = property_with_unit(
            mendeleev["molar_heat_capacity"],
            "J/(mol K)",
        )
        specific_heat = property_with_unit(
            mendeleev["specific_heat_capacity"],
            "J/(g K)",
        )
        fusion_heat = property_with_unit(mendeleev["fusion_heat"], "kJ/mol")
        vaporization_heat = property_with_unit(
            mendeleev["evaporation_heat"],
            "kJ/mol",
        )
        calculated_covalent_radius = finite_float(
            mendeleev["covalent_radius_cordero"]
        )
        covalent_radius = (
            int(round(calculated_covalent_radius))
            if calculated_covalent_radius is not None
            and calculated_covalent_radius > 0
            else None
        )
        calculated_vdw_radius = finite_float(mendeleev["vdw_radius"])
        van_der_waals_radius = (
            int(round(calculated_vdw_radius))
            if calculated_vdw_radius is not None and calculated_vdw_radius > 0
            else None
        )
        abundance = abundance_note(mendeleev)
        if (
            radius_value is not None
            or covalent_radius is not None
            or van_der_waals_radius is not None
            or thermal
            or molar_heat
            or specific_heat
            or fusion_heat
            or vaporization_heat
            or abundance
        ):
            source_ids.append("mendeleev-elements-db")

        crystals = crystal_fields(atomic_number, pubchem, ase, taha, mendeleev)
        if crystals["_usesAse"]:
            source_ids.append("ase-reference-states")
        if crystals["_usesMendeleev"]:
            source_ids.append("mendeleev-elements-db")
        if crystals["_usesTaha"]:
            source_ids.append("taha-elements-ccby")
        if crystals["spaceGroup"] and not crystals["_usesTaha"]:
            source_ids.append("wikipedia-space-groups")
        if taha["thermalExpansion"] is not None:
            source_ids.append("taha-elements-ccby")
        if atomic_number == 6:
            source_ids.append("wikipedia-graphite")
        if atomic_number in pug_oxidation_predictions:
            source_ids.append("pubchem-pug-view")

        magnetic_moment = finite_float(magnetic_moments.get(atomic_number))
        if magnetic_moment is not None:
            source_ids.append("ase-reference-states")

        image = image_rows.get(atomic_number) or {}
        image_url = clean_string(image.get("url"))
        image_title = clean_string(image.get("title"))
        image_attribution = clean_string(image.get("attribution"))
        if image_title == "No Image Found":
            image_url = None
            image_title = None
            image_attribution = None
        if image_url and image_attribution:
            source_ids.extend(["wikimedia-commons-images", "bowser-image-index"])
        else:
            image_url = None
            image_title = None
            image_attribution = None

        standard_state = clean_string(pubchem["StandardState"])
        first_ionization = finite_float(pubchem["IonizationEnergy"])
        electron_affinity = finite_float(pubchem["ElectronAffinity"])
        oxidation_states = normalize_oxidation_states(pubchem["OxidationStates"])

        prediction_flags: list[str] = []
        if standard_state and standard_state.lower().startswith("expected to be"):
            prediction_flags.append("standardState")
        if pug_oxidation_predictions.get(atomic_number):
            prediction_flags.append("oxidationStates")

        unique_source_ids = list(dict.fromkeys(source_ids))
        unknown_sources = set(unique_source_ids) - SOURCE_IDS
        if unknown_sources:
            raise ValueError(f"Unknown source ids for {atomic_number}: {unknown_sources}")

        elements.append(
            {
                "atomicNumber": atomic_number,
                "crystalSystem": crystals["crystalSystem"],
                "structureType": crystals["structureType"],
                "spaceGroup": crystals["spaceGroup"],
                "spaceGroupNumber": crystals["spaceGroupNumber"],
                "latticeParameters": crystals["latticeParameters"],
                "axisRatio": crystals["axisRatio"],
                "debyeTemperature": crystals["debyeTemperature"],
                "atomicRadiusPm": radius_value,
                "atomicRadiusType": radius_type,
                "covalentRadiusPm": covalent_radius,
                "vanDerWaalsRadiusPm": van_der_waals_radius,
                "oxidationStates": oxidation_states,
                "firstIonizationEv": first_ionization,
                "electronAffinityEv": electron_affinity,
                "naturalAbundance": abundance,
                "magneticOrdering": None,
                "thermalConductivity": thermal,
                "molarHeatCapacity": molar_heat,
                "specificHeat": specific_heat,
                "fusionHeat": fusion_heat,
                "vaporizationHeat": vaporization_heat,
                "thermalExpansion": taha["thermalExpansion"],
                "structureNote": crystals["structureNote"],
                "standardState": standard_state,
                "latticeParameterPm": crystals["latticeParameterPm"],
                "imageUrl": image_url,
                "imageTitle": image_title,
                "imageAttribution": image_attribution,
                "groundStateMagneticMomentBm": magnetic_moment,
                "predictionFlags": prediction_flags,
                "sourceIds": unique_source_ids,
            }
        )

    metadata = {
        "schemaVersion": 1,
        "generatedDate": date.today().isoformat(),
        "sources": SOURCES,
        "fieldSemantics": {
            "crystalSystem": "Crystal system for a source-reported representative "
            "solid phase; the note identifies when that phase is not the standard state.",
            "structureType": "Crystal/structure prototype label from a reference-state source.",
            "spaceGroup": "Space-group symbol and International Tables number; null if not fixed by the source.",
            "spaceGroupNumber": "International Tables space-group number, 1 through 230.",
            "latticeParameters": "Source-supplied lattice axes in picometres; absent axes and angles are not inferred.",
            "axisRatio": "Source-supplied c/a ratio for non-cubic cells; otherwise null.",
            "debyeTemperature": "Always null until a uniformly licensed, traceable Debye-temperature source is selected.",
            "atomicRadiusPm": "Preferred single radius in picometres: empirical > covalent > van der Waals.",
            "atomicRadiusType": "Definition and citation family for atomicRadiusPm.",
            "covalentRadiusPm": "Cordero 2008 covalent radius in picometres.",
            "vanDerWaalsRadiusPm": "Mendeleev-selected van der Waals radius in picometres.",
            "oxidationStates": "Common oxidation states from PubChem, not formal charges.",
            "firstIonizationEv": "First ionization energy of the neutral atom in electronvolts.",
            "electronAffinityEv": "Electron affinity in electronvolts; sign convention follows PubChem.",
            "naturalAbundance": "Mass-based Earth's-crust and ocean abundance, not isotopic abundance.",
            "magneticOrdering": "Long-range magnetic order; null because no uniform licensed source was selected.",
            "thermalConductivity": "Text value at about 25 C in W/(m K).",
            "molarHeatCapacity": "Text value at about 25 C and 1 bar in J/(mol K).",
            "specificHeat": "Specific heat capacity at about 25 C and 1 bar in J/(g K).",
            "fusionHeat": "Enthalpy of fusion in kJ/mol from Mendeleev's CRC-derived field.",
            "vaporizationHeat": "Evaporation heat in kJ/mol from Mendeleev's CRC-derived field.",
            "thermalExpansion": "Linear thermal expansion in 1/K from the pinned Taha snapshot.",
            "structureNote": "Why crystal fields are null or which reference state was selected.",
            "standardState": "PubChem standard state wording; 'Expected to be...' is a prediction.",
            "latticeParameterPm": "Representative a-axis length in pm when supplied; use latticeParameters for additional supplied axes.",
            "imageUrl": "Remote public element-image URL, typically Wikimedia Commons "
            "or the attributed image museum; not bundled in the APK.",
            "imageTitle": "Upstream caption, including explicit warnings when an image is illustrative.",
            "imageAttribution": "Author, license, and source wording required for attribution.",
            "groundStateMagneticMomentBm": "Ground-state atomic magnetic moment in Bohr magnetons; not magnetic ordering.",
            "predictionFlags": "Fields explicitly marked predicted by the selected upstream data.",
        },
        "notes": [
            "All absent values are JSON null. No value is inferred from element category or group.",
            "PUG View records are available per element by substituting atomicNumber in the source URL template.",
            "PUG View oxidation-state records for atomic numbers 110-118 are used only "
            "to set predictionFlags; displayed oxidation values come from the PubChem periodic table.",
            "Thermal, heat-capacity, fusion, and evaporation units and reference conditions are taken from Mendeleev propertymetadata.",
            "Thermal conductivity can depend on phase, allotrope, purity, and orientation; "
            "source scalars are summaries, not engineering design values.",
            "For gas/liquid standard states, low-temperature solid structures may be shown only with an explicit reference-phase note.",
            "Debye temperature remains null because no selected source provides a uniform, traceable, redistributable field.",
            "Magnetic ordering is intentionally unresolved when no uniform licensed source was available; atomic magnetic moment is a distinct quantity.",
            "Image files are not bundled. imageUrl, imageTitle, and imageAttribution should "
            "all be shown when the app displays an image.",
        ],
        "fieldSources": {
            "crystalSystem": [
                "taha-elements-ccby",
                "ase-reference-states",
                "mendeleev-elements-db",
            ],
            "structureType": ["ase-reference-states", "mendeleev-elements-db"],
            "spaceGroup": [
                "taha-elements-ccby",
                "ase-reference-states",
                "wikipedia-space-groups",
            ],
            "spaceGroupNumber": [
                "taha-elements-ccby",
                "ase-reference-states",
                "wikipedia-space-groups",
            ],
            "latticeParameters": [
                "taha-elements-ccby",
                "ase-reference-states",
                "mendeleev-elements-db",
            ],
            "axisRatio": ["ase-reference-states"],
            "debyeTemperature": [],
            "atomicRadiusPm": ["mendeleev-elements-db"],
            "atomicRadiusType": ["mendeleev-elements-db"],
            "covalentRadiusPm": ["mendeleev-elements-db"],
            "vanDerWaalsRadiusPm": ["mendeleev-elements-db"],
            "oxidationStates": ["pubchem-pug-periodictable"],
            "firstIonizationEv": ["pubchem-pug-periodictable"],
            "electronAffinityEv": ["pubchem-pug-periodictable"],
            "naturalAbundance": ["mendeleev-elements-db"],
            "thermalConductivity": ["mendeleev-elements-db"],
            "molarHeatCapacity": ["mendeleev-elements-db"],
            "specificHeat": ["mendeleev-elements-db"],
            "fusionHeat": ["mendeleev-elements-db"],
            "vaporizationHeat": ["mendeleev-elements-db"],
            "thermalExpansion": ["taha-elements-ccby"],
            "standardState": ["pubchem-pug-periodictable"],
            "latticeParameterPm": ["ase-reference-states", "mendeleev-elements-db"],
            "imageUrl": ["wikimedia-commons-images", "bowser-image-index"],
            "imageTitle": ["wikimedia-commons-images", "bowser-image-index"],
            "imageAttribution": ["wikimedia-commons-images", "bowser-image-index"],
            "groundStateMagneticMomentBm": ["ase-reference-states"],
            "predictionFlags": ["pubchem-pug-periodictable", "pubchem-pug-view"],
        },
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
    elements = document["elements"]
    if len(elements) != 118:
        raise ValueError(f"Expected 118 elements, got {len(elements)}")
    if [item["atomicNumber"] for item in elements] != list(range(1, 119)):
        raise ValueError("atomicNumber values are not continuous and unique from 1 through 118")

    source_ids = {source["id"] for source in document["metadata"]["sources"]}
    if source_ids != SOURCE_IDS:
        raise ValueError("metadata.sources does not match the declared source registry")

    for item in elements:
        atomic_number = item["atomicNumber"]
        if list(item) != ELEMENT_FIELDS:
            raise ValueError(f"Unexpected field order/set for element {atomic_number}")
        if not item["sourceIds"]:
            raise ValueError(f"Element {atomic_number} has no sourceIds")
        if set(item["sourceIds"]) - source_ids:
            raise ValueError(f"Element {atomic_number} references an unknown source id")
        if not isinstance(item["predictionFlags"], list):
            raise ValueError(f"Element {atomic_number} predictionFlags is not a list")
        radius = item["atomicRadiusPm"]
        if radius is not None and (
            isinstance(radius, bool) or not isinstance(radius, int) or radius <= 0
        ):
            raise ValueError(f"Element {atomic_number} atomicRadiusPm is invalid")
        for field in ("firstIonizationEv", "electronAffinityEv"):
            value = item[field]
            if value is not None and (
                isinstance(value, bool) or not isinstance(value, (int, float))
            ):
                raise ValueError(f"Element {atomic_number} {field} is not numeric/null")
        if item["imageUrl"] and not item["imageUrl"].startswith("https://"):
            raise ValueError(f"Element {atomic_number} imageUrl is not HTTPS")


def coverage(document: dict[str, Any]) -> dict[str, dict[str, Any]]:
    elements = document["elements"]
    result: dict[str, dict[str, Any]] = {}
    for field in ELEMENT_FIELDS:
        if field == "atomicNumber":
            continue
        populated = [
            item["atomicNumber"]
            for item in elements
            if item[field] is not None
            and not (isinstance(item[field], list) and len(item[field]) == 0)
        ]
        result[field] = {
            "count": len(populated),
            "of": 118,
            "percent": round(len(populated) * 100.0 / 118.0, 2),
        }
    return result


def sample(document: dict[str, Any], atomic_number: int) -> dict[str, Any]:
    return next(
        item for item in document["elements"] if item["atomicNumber"] == atomic_number
    )


def main() -> int:
    args = parse_args()
    cache = args.cache_dir.resolve()
    cache.mkdir(parents=True, exist_ok=True)

    paths: dict[str, Path] = {}
    for url, filename in SOURCE_FILES.items():
        path = cache / filename
        print(f"source {url} -> {path}", file=sys.stderr)
        download_snapshot(url, path, args.force_download)
        paths[url] = path

    pubchem_rows = parse_pubchem(paths[PUB_CHEM_PERIODIC_TABLE_URL])
    image_rows = parse_image_index(paths[BOWSER_IMAGE_INDEX_URL])
    ase_rows = parse_ase_reference_states(paths[ASE_REFERENCE_STATES_URL])
    magnetic_moments = parse_ase_magnetic_moments(paths[ASE_REFERENCE_STATES_URL])
    mendeleev_rows = load_mendeleev(paths[MENDELEEV_DB_URL])
    taha_rows = parse_taha_crystal_rows(paths[TAHA_CSV_URL])
    pug_oxidation_predictions: dict[int, bool] = {}
    for atomic_number in range(110, 119):
        url = PUB_CHEM_PUG_VIEW_URL.format(atomicNumber=atomic_number)
        path = cache / f"pubchem-pug-view-{atomic_number}.json"
        print(f"source {url} -> {path}", file=sys.stderr)
        download_snapshot(url, path, args.force_download)
        pug_oxidation_predictions[atomic_number] = (
            parse_pug_view_oxidation_prediction(path)
        )

    document = build_document(
        pubchem_rows,
        image_rows,
        ase_rows,
        magnetic_moments,
        mendeleev_rows,
        taha_rows,
        pug_oxidation_predictions,
    )
    validate_document(document)

    DEFAULT_OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with DEFAULT_OUTPUT.open("w", encoding="utf-8", newline="\n") as output:
        json.dump(
            document,
            output,
            ensure_ascii=False,
            indent=2,
            allow_nan=False,
        )
        output.write("\n")

    with DEFAULT_OUTPUT.open("r", encoding="utf-8") as source:
        reparsed = json.load(source)
    validate_document(reparsed)

    digest = hashlib.sha256(DEFAULT_OUTPUT.read_bytes()).hexdigest()
    report = {
        "validation": "ok",
        "output": str(DEFAULT_OUTPUT),
        "sha256": digest,
        "elementCount": len(document["elements"]),
        "atomicNumbers": "1..118 continuous and unique",
        "coverage": coverage(document),
        "samples": {
            symbol: sample(document, atomic_number)
            for symbol, atomic_number in {
                "H": 1,
                "C": 6,
                "Fe": 26,
                "Hg": 80,
                "Og": 118,
            }.items()
        },
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
