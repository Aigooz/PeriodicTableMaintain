#!/usr/bin/env python3
"""Validate the isotope authority snapshot and build Android assets/audit.

This second stage has no network or database dependency. It verifies the
checked-in reference SHA-256, repeats the release-critical structural checks,
and writes a deterministic audit explaining every selected value's authority.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import math
import re
from collections import Counter
from pathlib import Path
from typing import Any


SCRIPT_DIR = Path(__file__).resolve().parent
MAINTAINER_ROOT = SCRIPT_DIR.parent
DEFAULT_REFERENCE = SCRIPT_DIR / "data" / "nuclide_reference_authority.json"
DEFAULT_ASSETS = MAINTAINER_ROOT / "app" / "src" / "main" / "assets"
DEFAULT_AUDIT_MD = MAINTAINER_ROOT / "ISOTOPE_AUDIT.md"
DEFAULT_DATA_SOURCES = DEFAULT_ASSETS / "DATA_SOURCES.md"

EXPECTED_REFERENCE_SCHEMA = 2
EXPECTED_REFERENCE_SHA256 = (
    "476fedd5e4d490a3d1474f2f3f3de6547005aa79108ff2e2d4b158ccae5b77fc"
)
EXPECTED_GROUND_ROWS = 3384
EXPECTED_ISOMER_ROWS = 1
EXPECTED_TOTAL_ROWS = 3385
EXPECTED_STABLE_ROWS = 253
EXPECTED_MISSING_MASS_ROWS = 29
EXPECTED_NUBASE_SHA256 = (
    "1585a5eea86c5e17e90307c7e6e786d060049c4039e392a261ff6db977df9859"
)
EXPECTED_STABLE_SHA256 = (
    "34bd6a5bcc97704642b61c3c318d73d4614731446b4851f54c750b92420981a0"
)
EXPECTED_IAEA_SHA256 = (
    "8aee5dc431af1e35fcb49746387b83e927b3c300e7787defbda621a08212c795"
)

ALLOWED_UNITS = {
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
ALLOWED_QUALIFIERS = {None, "<", ">", ">=", "~"}

REQUIRED_NONSTABLE = {
    (19, "32"): "K-32",
    (30, "54"): "Zn-54",
    (38, "89"): "Sr-89",
    (41, "92"): "Nb-92",
    (41, "94"): "Nb-94",
    (49, "127"): "In-127",
    (76, "184"): "Os-184",
}
REQUIRED_STABLE = {
    (49, "113"): "In-113",
    (52, "120"): "Te-120",
    (53, "127"): "I-127",
}

ANDROID_ROW_KEYS = (
    "elementNumber",
    "symbol",
    "nucleid",
    "mass",
    "period",
    "periodUnit",
    "periodUnitLabel",
    "periodQualifier",
    "stable",
    "spin",
)
DATA_SOURCES_MARKER = "<!-- isotope-authority:begin -->"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise RuntimeError(message)


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def canonical_json(value: Any) -> str:
    return json.dumps(value, ensure_ascii=False, indent=2, sort_keys=False) + "\n"


def write_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def merge_data_sources(path: Path, isotope_text: str) -> str:
    existing = path.read_text(encoding="utf-8") if path.is_file() else ""
    prefix = existing.split(DATA_SOURCES_MARKER, 1)[0].rstrip()
    return f"{prefix}\n\n{DATA_SOURCES_MARKER}\n{isotope_text.lstrip()}"


def finite_number(value: Any, label: str) -> float | None:
    if value is None:
        return None
    require(isinstance(value, (int, float)), f"{label} is not numeric: {value!r}")
    number = float(value)
    require(math.isfinite(number), f"{label} is not finite: {value!r}")
    return number


def validate_reference_header(reference: dict[str, Any]) -> None:
    require(
        reference.get("schemaVersion") == EXPECTED_REFERENCE_SCHEMA,
        "authority reference schemaVersion mismatch",
    )
    sources = reference.get("sources")
    require(isinstance(sources, dict), "authority reference lacks sources")
    require(
        sources["nubase2020"]["sha256"] == EXPECTED_NUBASE_SHA256,
        "reference NUBASE SHA-256 is not the reviewed source",
    )
    require(
        sources["nubase2020StableGroundStates"]["sha256"] == EXPECTED_STABLE_SHA256,
        "reference stable CSV SHA-256 is not the reviewed source",
    )
    require(
        sources["iaeaNuDat"]["sha256"] == EXPECTED_IAEA_SHA256,
        "reference IAEA SHA-256 is not the reviewed source",
    )


def validate_row(row: dict[str, Any]) -> None:
    z = row["elementNumber"]
    mass_number = row["massNumber"]
    mass = finite_number(row["mass"], f"{row.get('symbol')}-{row.get('nucleid')} mass")
    period = finite_number(
        row["period"],
        f"{row.get('symbol')}-{row.get('nucleid')} period",
    )
    require(isinstance(z, int) and 1 <= z <= 118, f"invalid element number: {row}")
    require(isinstance(mass_number, int) and mass_number > 0, f"invalid mass number: {row}")
    require(bool(row["symbol"]), f"empty symbol: {row}")
    require(
        re.fullmatch(r"\d+[a-z]?", row["nucleid"]) is not None,
        f"invalid nucleid: {row}",
    )
    require(
        int(re.match(r"\d+", row["nucleid"]).group(0)) == mass_number,
        f"nucleid/massNumber mismatch: {row}",
    )
    require(row["periodUnit"] in ALLOWED_UNITS, f"invalid period unit: {row}")
    require(row["periodUnitLabel"], f"empty period unit label: {row}")
    require(row["periodQualifier"] in ALLOWED_QUALIFIERS, f"invalid qualifier: {row}")
    require(
        isinstance(row["stable"], bool),
        f"stable flag is not boolean: {row}",
    )
    stable = row["stable"]
    require(
        (row["periodUnit"] == "stable") == stable,
        f"stable/unit mismatch: {row}",
    )
    require(not stable or mass is not None, f"stable row lacks a mass: {row}")
    require(
        not stable or (period is None and row["periodQualifier"] is None),
        f"stable row retained a numeric half-life: {row}",
    )
    require(
        row["periodQualifier"] is None or period is not None,
        f"qualifier exists without a half-life: {row}",
    )
    require(
        stable or row["periodUnit"] == "unknown" or period is not None,
        f"non-stable row has a unit but no value: {row}",
    )
    require(
        row["periodUnit"] != "unknown"
        or (period is None and row["periodQualifier"] is None),
        f"unknown half-life carries a value: {row}",
    )
    require(
        mass is None
        or (
            0.0 < mass < 400.0
            and abs(mass - mass_number) <= 0.35
        ),
        f"Kotlin-incompatible mass: {row}",
    )
    require(period is None or period > 0.0, f"non-positive half-life: {row}")
    require(
        row["massSource"] in {"IAEA NuDat", "NUBASE2020", "unavailable"},
        f"unknown mass source: {row}",
    )
    require(
        row["periodSource"]
        in {
            "IAEA NuDat",
            "IAEA NuDat (half_life_sec for energy unit)",
            "NUBASE2020",
            "NUBASE2020 (systematic half-life)",
            "unavailable",
        },
        f"unknown half-life source: {row}",
    )


def validate_reference(reference: dict[str, Any]) -> list[dict[str, Any]]:
    validate_reference_header(reference)
    rows = reference.get("nuclides")
    require(isinstance(rows, list), "reference lacks nuclides array")
    require(len(rows) == EXPECTED_TOTAL_ROWS, "reference total count mismatch")

    seen: set[tuple[int, str]] = set()
    for row in rows:
        validate_row(row)
        key = (row["elementNumber"], row["nucleid"])
        require(key not in seen, f"duplicate output identity: {key}")
        seen.add(key)

    ground_rows = [row for row in rows if row["state"] == "ground"]
    isomer_rows = [row for row in rows if row["state"] != "ground"]
    require(len(ground_rows) == EXPECTED_GROUND_ROWS, "ground row count mismatch")
    require(len(isomer_rows) == EXPECTED_ISOMER_ROWS, "isomer row count mismatch")
    require(
        {row["elementNumber"] for row in ground_rows} == set(range(1, 119)),
        "not every element has at least one ground-state row",
    )
    require(
        sum(1 for row in rows if row["stable"]) == EXPECTED_STABLE_ROWS,
        "stable row count mismatch",
    )
    require(
        sum(1 for row in rows if row["mass"] is None) == EXPECTED_MISSING_MASS_ROWS,
        "missing-mass count mismatch",
    )

    index = {(row["elementNumber"], row["nucleid"]): row for row in rows}
    for key, label in REQUIRED_NONSTABLE.items():
        require(not index[key]["stable"], f"{label} must be non-stable")
    for key, label in REQUIRED_STABLE.items():
        row = index[key]
        require(row["stable"], f"{label} must be stable")
        require(
            row["period"] is None
            and row["periodQualifier"] is None
            and row["periodUnit"] == "stable",
            f"{label} stable half-life was not cleared",
        )

    u239n = index[(92, "239n")]
    require(u239n["mass"] is None, "U-239n mass must be null")
    require(not u239n["stable"], "U-239n must be non-stable")
    require(u239n["massNumber"] == 239, "U-239n mass number mismatch")
    return rows


def android_rows(rows: list[dict[str, Any]]) -> list[dict[str, Any]]:
    return [
        {key: row[key] for key in ANDROID_ROW_KEYS}
        for row in rows
    ]


def source_value(row: dict[str, Any], field: str) -> dict[str, Any]:
    if field == "mass":
        return {
            "value": row["mass"],
            "source": row["massSource"],
            "note": (
                "no parser-compatible IAEA or non-systematic NUBASE mass"
                if row["mass"] is None
                else "IAEA atomic_mass preferred"
                if row["massSource"] == "IAEA NuDat"
                else "NUBASE mass excess converted to u"
            ),
        }
    if field == "stable":
        return {
            "value": row["stable"],
            "source": "NUBASE2020",
            "note": "NUBASE2020 stbl is decisive",
        }
    return {
        "value": row["period"],
        "unit": row["periodUnit"],
        "qualifier": row["periodQualifier"],
        "source": row["periodSource"],
        "note": (
            "cleared because NUBASE2020 marks the state stable"
            if row["stable"]
            else "numeric IAEA value preferred"
            if row["periodSource"].startswith("IAEA")
            else "NUBASE fallback or unavailable"
        ),
    }


def build_audit(reference: dict[str, Any], rows: list[dict[str, Any]]) -> dict[str, Any]:
    sources = reference["sources"]
    statistics = reference["statistics"]
    reconciliation = reference["reconciliation"]
    stable_cleared = [
        f"{row['symbol']}-{row['nucleid']}"
        for row in rows
        if row["stable"]
        and row["periodSource"] == "NUBASE2020"
    ]
    records = []
    for row in rows:
        records.append(
            {
                "elementNumber": row["elementNumber"],
                "symbol": row["symbol"],
                "nucleid": row["nucleid"],
                "mass": source_value(row, "mass"),
                "stable": source_value(row, "stable"),
                "halfLife": source_value(row, "halfLife"),
            }
        )

    u239n = next(
        row
        for row in rows
        if row["elementNumber"] == 92 and row["nucleid"] == "239n"
    )
    return {
        "schemaVersion": 2,
        "generatedDate": reference["generatedDate"],
        "reference": {
            "path": "scripts/data/nuclide_reference_authority.json",
            "sha256": sha256_file(DEFAULT_REFERENCE),
            "schemaVersion": reference["schemaVersion"],
        },
        "sources": sources,
        "authorityPolicy": reference["authorityPolicy"],
        "selection": reference["selection"],
        "reconciliation": reconciliation,
        "statistics": {
            **statistics,
            "stableHalfLivesCleared": stable_cleared,
            "qualifiedHalfLives": sum(
                1 for row in rows if row["periodQualifier"] is not None
            ),
            "unknownHalfLives": sum(
                1 for row in rows if row["periodUnit"] == "unknown"
            ),
            "massNulls": sum(1 for row in rows if row["mass"] is None),
        },
        "reviewedNuclides": {
            "nonStable": sorted(REQUIRED_NONSTABLE.values()),
            "stable": sorted(REQUIRED_STABLE.values()),
            "isomer": {
                "name": "U-239n",
                "stable": u239n["stable"],
                "mass": u239n["mass"],
                "periodUnit": u239n["periodUnit"],
            },
        },
        "records": records,
    }


def render_markdown(
    reference: dict[str, Any],
    audit: dict[str, Any],
    reference_sha: str,
) -> str:
    stats = reference["statistics"]
    reconciliation = reference["reconciliation"]
    selection = reference["selection"]
    stable_cleared = audit["statistics"]["stableHalfLivesCleared"]
    lines = [
        "# 同位素数据清洗审计",
        "",
        "## 结果",
        "",
        f"- 地面态：**{stats['groundCount']}**",
        f"- 异构态：**{stats['isomerCount']}**（仅 U-239n）",
        f"- 最终记录：**{stats['totalCount']}**",
        f"- NUBASE 稳定核素：**{stats['stableCount']}**",
        f"- 质量空值：**{stats['missingMassCount']}**",
        f"- 半衰期未知：**{stats['unknownHalfLifeCount']}**",
        f"- 权威中间快照 SHA-256：`{reference_sha}`",
        "",
        "## 权威优先级",
        "",
        "1. NUBASE2020 决定稳定集合和稳定状态。只要 NUBASE 为 `stbl`，最终半衰期必为 `null`、单位为 `stable`，即使 IAEA NuDat 有数值也不保留。",
        "2. IAEA NuDat 优先提供质量、半衰期数值和单位。质量先转成 u；能量单位的半衰期只用 `half_life_sec` 转换。",
        "3. IAEA 标为 STABLE、但 NUBASE 非稳定时，最终按 NUBASE 判为非稳定，并尽量保留 NUBASE 数值半衰期。",
        "4. IAEA 缺质量时使用 NUBASE mass excess；带 `#` 的系统估计不填成实验质量。未知质量和半衰期保持 `null` / `unknown`。",
        "",
        "## 身份选择",
        "",
        f"- IAEA 原始 {selection['iaeaAllRows']} 行，排除 {selection['iaeaNeutronRowsExcluded']} 条 Z=0 中子记录后为 {selection['iaeaGroundRows']} 条地面态。",
        "- 显式补入 NUBASE-only 的 K-32：其 NUBASE 质量为系统估计 `21990#`，因此最终质量为空；NUBASE 无半衰期且非稳定，最终为 `unknown`。",
        "- NUBASE 另外唯一一条已知质量、但 IAEA 未收录的 Li-13 不进入 3384 行工程集合；其身份不用于发布计数。",
        "- 同位素同质异位态仅显式加入 U-239n。NUBASE 的 mass excess `53070#` 属系统估计，故质量为空；半衰期 `>250 ns` 保留为 250 + `>`。",
        "",
        "## 两源调和",
        "",
        f"- IAEA STABLE 被 NUBASE 改判非稳定：{', '.join(reconciliation['iaeaStableOverriddenByNubase']) or '无'}。",
        f"- NUBASE 稳定、IAEA 未标稳定：{', '.join(reconciliation['nubaseStableAddedVersusIaea']) or '无'}。",
        f"- IAEA 质量不兼容、由 NUBASE 替换：{', '.join(reconciliation['iaeaInvalidMassReplacedByNubase']) or '无'}。",
        "- Sr-89 半衰期采用 IAEA `50.563 d`；NUBASE-only K-32 无半衰期。",
        "- In-127 的 IAEA `1.09 s` 与 NUBASE `1.086 s` 均可用，按 IAEA 优先，最终显示 IAEA 值。",
        "- Nb-92、Nb-94、Os-184 采用 IAEA 的数值/单位与限定符；NUBASE 仅提供稳定裁决。",
        "",
        "## 结构校验",
        "",
        f"- NUBASE ground：{selection['nubaseGroundRows']}；其中非系统质量 {selection['nubaseKnownMassGroundRows']}，系统估计质量 {selection['nubaseSystematicMassExcludedRows']}。",
        f"- IAEA 初始 STABLE：{selection['iaeaStableRowsBeforeNubaseOverride']}；NUBASE 最终稳定：{stats['stableCount']}。",
        "- 每条最终记录都有 `periodQualifier` 字段，值为 `null` 或明确的 `<`、`>`、`>=`、`~`。",
        "- 非稳定且单位已知的记录均有正数半衰期；`unknown` 单位不得伴随数值或限定符。",
        "- 质量必须能被 Kotlin parser 接受：`0 < mass < 400` 且与质量数相差不超过 0.35 u。",
        "",
        "### 稳定半衰期清空",
        "",
        f"共 {len(stable_cleared)} 条 NUBASE 稳定核素；其中 {stats['stableCount']} 条最终为稳定单位且 `period=null`。",
        "",
        "## 复现与许可",
        "",
        "构建脚本只读取本地文件，不联网下载。三份输入 SHA-256 固定在两个脚本中；任何来源更新都会使生成失败，直到人工复核并修改期望值。",
        "",
        "- NUBASE2020 论文及表：Creative Commons Attribution 3.0（CC BY 3.0）；再分发应保留作者、标题、期刊引用和 DOI。",
        "- NUBASE 稳定 CSV 是从 NUBASE 原始表生成的确定性摘录，许可义务随上游。",
        "- IAEA NuDat 快照在本地资料中没有发现逐条再分发许可文本；已在 DATA_SOURCES 标为发布前需复核的上游风险。",
        "",
        "完整逐条来源字段见 `app/src/main/assets/isotope_audit.json`。",
        "",
    ]
    return "\n".join(lines)


def render_data_sources(audit: dict[str, Any]) -> str:
    reference = audit["reference"]
    sources = audit["sources"]
    stats = audit["statistics"]
    reconciliation = audit["reconciliation"]
    lines = [
        "## 同位素数据来源与使用边界",
        "",
        "生成日期：2026-11-29",
        "交付文件：`app/src/main/assets/isotopes_clean.json`、`app/src/main/assets/isotope_audit.json`、`ISOTOPE_AUDIT.md`。",
        "",
        "### 权威来源",
        "",
        "| 来源 | 用途 | 固定 SHA-256 | 许可 / 边界 |",
        "| --- | --- | --- | --- |",
        "| NUBASE2020（`nubase_4.mas20`） | 稳定集合与状态、质量及半衰期回退、自旋回退 | "
        f"`{sources['nubase2020']['sha256']}` | CC BY 3.0；引用 Kondev et al., Chin. Phys. C 45, 030001 (2021), DOI 10.1088/1674-1137/abddae |",
        "| NUBASE2020 稳定地面态摘录 | 253 条稳定核素的确定性审计清单 | "
        f"`{sources['nubase2020StableGroundStates']['sha256']}` | 继承 NUBASE 的署名义务 |",
        "| IAEA Nuclear Data Services / NuDat ground states | 优先质量、半衰期数值与单位、地面态身份 | "
        f"`{sources['iaeaNuDat']['sha256']}` | 本地快照未附逐条再分发许可；发布前需重新核对 IAEA 当前条款 |",
        "",
        "没有使用 APK、`REA_ARTIFACT`、解包 SQLite 或其他远程服务生成同位素资产。所有读取均为只读；脚本不联网下载。",
        "",
        "### 字段约定",
        "",
        "| 字段 | 约定 |",
        "| --- | --- |",
        "| `elementNumber` | 1–118 的原子序数。 |",
        "| `symbol` | 与元素主表完全一致的化学符号。 |",
        "| `nucleid` | 质量数；异构态追加一个小写后缀，目前仅 `239n`。 |",
        "| `mass` | 原子质量（u）；IAEA 微 u 转 u，IAEA 无值时用 NUBASE mass excess，系统估计质量保持 `null`。 |",
        "| `period` | 半衰期数值幅度；只保留 `<`、`>`、`>=`、`~` 以外的数值部分，不混入单位。 |",
        "| `periodUnit` | Kotlin parser 允许的单位 ID；稳定、未知分别用 `stable`、`unknown`。 |",
        "| `periodUnitLabel` | 面向 UI 的中文单位标签。 |",
        "| `periodQualifier` | 每条记录必有；`null`、`<`、`>`、`>=` 或 `~`。 |",
        "| `stable` | NUBASE 稳定性的布尔投影；稳定行必须同时具有有效质量并清空半衰期数值。 |",
        "| `spin` | IAEA `jp` 优先，缺失时用 NUBASE 自旋与宇称。 |",
        "",
        "`isotope_audit.json` 额外保留 `massSource`、`periodSource`、两源调和列表和逐条来源。Android 资产刻意只输出 parser 需要的字段，以减少运行时负担。",
        "",
        "### 完整性与冲突",
        "",
        f"- 最终 {stats['totalCount']} 条：{stats['groundCount']} ground + {stats['isomerCount']} U-239n。",
        f"- 稳定 {stats['stableCount']} 条；质量空值 {stats['massNulls']} 条；未知半衰期 {stats['unknownHalfLives']} 条。",
        f"- IAEA STABLE 被 NUBASE 改判非稳定：{', '.join(reconciliation['iaeaStableOverriddenByNubase']) or '无'}。",
        f"- NUBASE 稳定而 IAEA 未标稳定：{', '.join(reconciliation['nubaseStableAddedVersusIaea']) or '无'}。",
        "- K-32、Zn-54、Sr-89、Nb-92、Nb-94、In-127、Os-184 均按非稳定发布。",
        "- In-113、Te-120、I-127 均按稳定发布，半衰期值为 `null`。",
        "- U-239n 必须存在，`mass=null`、`stable=false`。",
        "- 1–118 每个元素至少有一条 ground；任何缺失都会使脚本失败。",
        "",
        "### 已知风险",
        "",
        "1. NUBASE 对极缺数据核素使用系统估计（`#`）；本管线不会把这些估计值伪装成实验质量。K-32、U-239n 因此保留质量空值。",
        "2. 跨单位比较仍需下游显式换算；`period` 只是所选单位下的数值幅度。",
        "3. `femtosecond` 不在 Kotlin parser 允许集合内，能量单位回退会跳过它并使用 `picosecond` 或 `attosecond`；这是 schema 兼容性边界，不是物理上禁止飞秒。",
        "4. 稳定判定是“NUBASE `stbl`”，不等同于绝对无限寿命；双 beta 衰变等实验室可观测过程仍可能出现在衰变模式字段中。",
        "5. IAEA NuDat 许可文本风险最高：若正式发布，应先确认 IAEA/NuDat 当前条款或取得明确授权；NUBASE 的 CC BY 3.0 要求保留署名、标题、引用与 DOI。",
        "",
        "### 复现",
        "",
        "```powershell",
        "python -B PeriodicTableMaintain/scripts/build_nuclide_reference.py `",
        "  --nubase C:\\Users\\Aigooz\\.codex\\tmp\\isotope_authority\\nubase_4.mas20 `",
        "  --iaea C:\\Users\\Aigooz\\.codex\\tmp\\PT-isotope-authority-20261129\\iaea-ground-states.csv",
        "python -B PeriodicTableMaintain/scripts/clean_isotopes.py",
        "```",
        "",
        f"权威中间快照：`{reference['path']}`，SHA-256 `{reference['sha256']}`。",
        "",
    ]
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--reference", type=Path, default=DEFAULT_REFERENCE)
    parser.add_argument("--assets", type=Path, default=DEFAULT_ASSETS)
    parser.add_argument("--audit-md", type=Path, default=DEFAULT_AUDIT_MD)
    parser.add_argument("--data-sources", type=Path, default=DEFAULT_DATA_SOURCES)
    args = parser.parse_args()

    reference_path = args.reference.resolve()
    reference_sha = sha256_file(reference_path)
    require(
        reference_sha == EXPECTED_REFERENCE_SHA256,
        f"reference SHA-256 mismatch: expected {EXPECTED_REFERENCE_SHA256}, got {reference_sha}",
    )
    reference = json.loads(reference_path.read_text(encoding="utf-8"))
    rows = validate_reference(reference)

    assets_dir = args.assets.resolve()
    audit_md_path = args.audit_md.resolve()
    data_sources_path = args.data_sources.resolve()
    clean_path = assets_dir / "isotopes_clean.json"
    audit_json_path = assets_dir / "isotope_audit.json"
    android = android_rows(rows)
    audit = build_audit(reference, rows)

    assets_dir.mkdir(parents=True, exist_ok=True)
    write_text(clean_path, canonical_json({"isotopes": android}))
    write_text(audit_json_path, canonical_json(audit))
    write_text(audit_md_path, render_markdown(reference, audit, reference_sha))
    write_text(
        data_sources_path,
        merge_data_sources(data_sources_path, render_data_sources(audit)),
    )

    print(f"reference_rows={len(rows)}")
    print(f"android_rows={len(android)}")
    print(f"stable={sum(1 for row in android if row['stable'])}")
    print(f"missing_mass={sum(1 for row in android if row['mass'] is None)}")
    print(f"reference_sha256={reference_sha}")
    print(f"clean_sha256={sha256_file(clean_path)}")
    print(f"audit_json_sha256={sha256_file(audit_json_path)}")
    print(f"clean_json={clean_path}")
    print(f"audit_json={audit_json_path}")
    print(f"audit_md={audit_md_path}")
    print(f"data_sources={data_sources_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
