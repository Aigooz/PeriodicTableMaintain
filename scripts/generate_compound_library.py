#!/usr/bin/env python3
"""Expand the offline compound index from systematic ion and series tables.

The curated records already present in compound_references.json are preserved.
Generated records are marked with _generatedBy so this script is idempotent.
"""

from __future__ import annotations

import json
import math
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
TARGET = ROOT / "app" / "src" / "main" / "assets" / "compound_references.json"
TAG = "compound-library-v3"


CATIONS = [
    # formula, charge, Chinese name, English name, polyatomic
    ("Li", 1, "锂", "Lithium", False),
    ("Na", 1, "钠", "Sodium", False),
    ("K", 1, "钾", "Potassium", False),
    ("Rb", 1, "铷", "Rubidium", False),
    ("Cs", 1, "铯", "Cesium", False),
    ("NH4", 1, "铵", "Ammonium", True),
    ("Ag", 1, "银", "Silver", False),
    ("Cu", 1, "铜(I)", "Copper(I)", False),
    ("Mg", 2, "镁", "Magnesium", False),
    ("Ca", 2, "钙", "Calcium", False),
    ("Sr", 2, "锶", "Strontium", False),
    ("Ba", 2, "钡", "Barium", False),
    ("Zn", 2, "锌", "Zinc", False),
    ("Fe", 2, "铁(II)", "Iron(II)", False),
    ("Fe", 3, "铁(III)", "Iron(III)", False),
    ("Cu", 2, "铜(II)", "Copper(II)", False),
    ("Mn", 2, "锰(II)", "Manganese(II)", False),
    ("Co", 2, "钴(II)", "Cobalt(II)", False),
    ("Ni", 2, "镍(II)", "Nickel(II)", False),
    ("Cd", 2, "镉(II)", "Cadmium(II)", False),
    ("Hg", 2, "汞(II)", "Mercury(II)", False),
    ("Sn", 2, "锡(II)", "Tin(II)", False),
    ("Pb", 2, "铅(II)", "Lead(II)", False),
    ("Al", 3, "铝", "Aluminum", False),
    ("Cr", 3, "铬(III)", "Chromium(III)", False),
    ("Bi", 3, "铋(III)", "Bismuth(III)", False),
    ("Au", 3, "金(III)", "Gold(III)", False),
]


ANIONS = [
    # formula, charge, Chinese salt prefix, English noun, Chinese ion name, tag, polyatomic
    ("F", 1, "氟化", "fluoride", "氟离子", "卤化物", False),
    ("Cl", 1, "氯化", "chloride", "氯离子", "卤化物", False),
    ("Br", 1, "溴化", "bromide", "溴离子", "卤化物", False),
    ("I", 1, "碘化", "iodide", "碘离子", "卤化物", False),
    ("O", 2, "氧化", "oxide", "氧离子", "氧化物", False),
    ("S", 2, "硫化", "sulfide", "硫离子", "硫化物", False),
    ("OH", 1, "氢氧化", "hydroxide", "氢氧根离子", "氢氧化物", True),
    ("NO3", 1, "硝酸", "nitrate", "硝酸根离子", "硝酸盐", True),
    ("NO2", 1, "亚硝酸", "nitrite", "亚硝酸根离子", "亚硝酸盐", True),
    ("SO4", 2, "硫酸", "sulfate", "硫酸根离子", "硫酸盐", True),
    ("SO3", 2, "亚硫酸", "sulfite", "亚硫酸根离子", "亚硫酸盐", True),
    ("CO3", 2, "碳酸", "carbonate", "碳酸根离子", "碳酸盐", True),
    ("HCO3", 1, "碳酸氢", "bicarbonate", "碳酸氢根离子", "碳酸氢盐", True),
    ("PO4", 3, "磷酸", "phosphate", "磷酸根离子", "磷酸盐", True),
    ("HPO4", 2, "磷酸氢", "hydrogen phosphate", "磷酸氢根离子", "磷酸盐", True),
    ("H2PO4", 1, "磷酸二氢", "dihydrogen phosphate", "磷酸二氢根离子", "磷酸盐", True),
    ("CH3COO", 1, "乙酸", "acetate", "乙酸根离子", "羧酸盐", True),
    ("C2O4", 2, "草酸", "oxalate", "草酸根离子", "羧酸盐", True),
    ("CN", 1, "氰化", "cyanide", "氰根离子", "氰化物", True),
    ("SCN", 1, "硫氰化", "thiocyanate", "硫氰根离子", "硫氰酸盐", True),
    ("ClO", 1, "次氯酸", "hypochlorite", "次氯酸根离子", "含氧酸盐", True),
    ("ClO2", 1, "亚氯酸", "chlorite", "亚氯酸根离子", "含氧酸盐", True),
    ("ClO3", 1, "氯酸", "chlorate", "氯酸根离子", "含氧酸盐", True),
    ("ClO4", 1, "高氯酸", "perchlorate", "高氯酸根离子", "含氧酸盐", True),
    ("BrO3", 1, "溴酸", "bromate", "溴酸根离子", "含氧酸盐", True),
    ("IO3", 1, "碘酸", "iodate", "碘酸根离子", "含氧酸盐", True),
    ("MnO4", 1, "高锰酸", "permanganate", "高锰酸根离子", "含氧酸盐", True),
    ("MnO4", 2, "锰酸", "manganate", "锰酸根离子", "含氧酸盐", True),
    ("CrO4", 2, "铬酸", "chromate", "铬酸根离子", "含氧酸盐", True),
    ("Cr2O7", 2, "重铬酸", "dichromate", "重铬酸根离子", "含氧酸盐", True),
    ("S2O3", 2, "硫代硫酸", "thiosulfate", "硫代硫酸根离子", "含氧酸盐", True),
    ("SiO3", 2, "硅酸", "silicate", "硅酸根离子", "硅酸盐", True),
    ("BO3", 3, "硼酸", "borate", "硼酸根离子", "硼酸盐", True),
    ("WO4", 2, "钨酸", "tungstate", "钨酸根离子", "钨酸盐", True),
    ("AsO4", 3, "砷酸", "arsenate", "砷酸根离子", "砷酸盐", True),
    ("SeO4", 2, "硒酸", "selenate", "硒酸根离子", "硒酸盐", True),
]


# Acids are handled explicitly instead of pairing H+ with every anion, which
# would otherwise generate non-names such as "氢氧化氢" (HOH) or "H2O".
ACIDS = [
    # formula, nameZh, nameEn, aliases
    ("HF", "氢氟酸", "Hydrofluoric acid", []),
    ("HCl", "盐酸", "Hydrochloric acid", ["氢氯酸"]),
    ("HBr", "氢溴酸", "Hydrobromic acid", []),
    ("HI", "氢碘酸", "Hydroiodic acid", []),
    ("H2S", "氢硫酸", "Hydrogen sulfide", ["硫化氢"]),
    ("HNO3", "硝酸", "Nitric acid", []),
    ("HNO2", "亚硝酸", "Nitrous acid", []),
    ("H2SO4", "硫酸", "Sulfuric acid", []),
    ("H2SO3", "亚硫酸", "Sulfurous acid", []),
    ("H2CO3", "碳酸", "Carbonic acid", []),
    ("H3PO4", "磷酸", "Phosphoric acid", []),
    ("H3BO3", "硼酸", "Boric acid", []),
    ("H2SiO3", "硅酸", "Silicic acid", []),
    ("HCN", "氢氰酸", "Hydrocyanic acid", ["氰化氢"]),
    ("HSCN", "硫氰酸", "Thiocyanic acid", []),
    ("HClO", "次氯酸", "Hypochlorous acid", []),
    ("HClO2", "亚氯酸", "Chlorous acid", []),
    ("HClO3", "氯酸", "Chloric acid", []),
    ("HClO4", "高氯酸", "Perchloric acid", []),
    ("HBrO3", "溴酸", "Bromic acid", []),
    ("HIO3", "碘酸", "Iodic acid", []),
    ("HMnO4", "高锰酸", "Permanganic acid", []),
    ("H2CrO4", "铬酸", "Chromic acid", []),
    ("H2Cr2O7", "重铬酸", "Dichromic acid", []),
    ("H2S2O3", "硫代硫酸", "Thiosulfuric acid", []),
    ("H2WO4", "钨酸", "Tungstic acid", []),
    ("H2SeO4", "硒酸", "Selenic acid", []),
    ("H3AsO4", "砷酸", "Arsenic acid", []),
]


CHINESE_ONES = ["零", "一", "二", "三", "四", "五", "六", "七", "八", "九"]
CHINESE_DIGITS = ["甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"]
ENGLISH_STEMS = [
    "meth", "eth", "prop", "but", "pent", "hex", "hept", "oct", "non", "dec",
    "undec", "dodec", "tridec", "tetradec", "pentadec", "hexadec", "heptadec",
    "octadec", "nonadec", "icos", "heneicos", "docos", "tricos", "tetracos",
    "pentacos", "hexacos", "heptacos", "octacos", "nonacos", "triacont",
]


def chinese_n(n: int) -> str:
    if n <= 10:
        return CHINESE_DIGITS[n - 1]
    tens, ones = divmod(n, 10)
    prefix = "十" if tens == 1 else CHINESE_ONES[tens] + "十"
    return prefix + (CHINESE_ONES[ones] if ones else "")


def english_stem(n: int) -> str:
    if n > len(ENGLISH_STEMS):
        raise ValueError(f"missing English stem for {n}")
    return ENGLISH_STEMS[n - 1]


def english_chain_name(n: int, suffix: str) -> str:
    stem = english_stem(n).capitalize()
    if suffix == "ane":
        return stem + "ane"
    if suffix == "ene":
        return stem + ("ene" if n <= 4 else "-1-ene")
    if suffix == "yne":
        return stem + ("yne" if n <= 4 else "-1-yne")
    raise ValueError(suffix)


def subscript(value: int) -> str:
    return "" if value == 1 else str(value)


def carbon(n: int) -> str:
    return "C" if n == 1 else f"C{n}"


def combine_formula(cation: tuple, anion: tuple) -> str:
    c_formula, c_charge, _, _, c_poly = cation
    a_formula, a_charge, _, _, _, _, a_poly = anion
    divisor = math.gcd(c_charge, a_charge)
    c_count = a_charge // divisor
    a_count = c_charge // divisor
    c_part = f"({c_formula})" if c_poly and c_count > 1 else c_formula
    a_part = f"({a_formula})" if a_poly and a_count > 1 else a_formula
    return f"{c_part}{subscript(c_count)}{a_part}{subscript(a_count)}"


def slug(value: str) -> str:
    value = value.lower().replace("(", "-").replace(")", "-")
    value = re.sub(r"[^a-z0-9]+", "-", value)
    return value.strip("-")


def base_record(
    *,
    record_id: str,
    formula: str,
    name_zh: str,
    name_en: str,
    kind: str,
    tags: list[str],
    phase: str,
    summary: str,
    common_use: str,
    safety_note: str,
    aliases: list[str] | None = None,
) -> dict:
    return {
        "id": record_id,
        "formula": formula,
        "molecularFormula": "",
        "formulaAliases": [],
        "nameZh": name_zh,
        "nameEn": name_en,
        "aliases": aliases or [],
        "kind": kind,
        "tags": tags,
        "phase": phase,
        "summary": summary,
        "commonUse": common_use,
        "safetyNote": safety_note,
        "_generatedBy": TAG,
    }


def inorganic_records() -> list[dict]:
    records: list[dict] = []
    for cation in CATIONS:
        c_formula, _, c_zh, c_en, _ = cation
        for anion in ANIONS:
            _, _, a_zh_prefix, a_en, ion_zh, tag, _ = anion
            # Ammonium oxide and ammonium sulfide are not useful stable reference
            # substances for a general-chemistry catalogue.
            if c_formula == "NH4" and a_en in {"oxide", "sulfide"}:
                continue
            formula = combine_formula(cation, anion)
            name_zh = f"{a_zh_prefix}{c_zh}"
            name_en = f"{c_en} {a_en}"
            record_id = slug(name_en)
            records.append(
                base_record(
                    record_id=record_id,
                    formula=formula,
                    name_zh=name_zh,
                    name_en=name_en,
                    kind="INORGANIC",
                    tags=["无机盐", "离子化合物", tag],
                    phase="固态（常见条件）",
                    summary=f"由{c_zh}离子与{ion_zh}按电中性比例构成的离子化合物。",
                    common_use="实验室试剂、教学示例及工业原料。",
                    safety_note="按安全技术说明书使用，避免吸入粉尘或误食。",
                )
            )
    return records


def acid_records() -> list[dict]:
    records: list[dict] = []
    for formula, name_zh, name_en, aliases in ACIDS:
        records.append(
            base_record(
                record_id=slug(name_en),
                formula=formula,
                name_zh=name_zh,
                name_en=name_en,
                kind="INORGANIC",
                tags=["无机酸", "酸"],
                phase="通常为液体、气体或其水溶液（视物质而定）",
                summary=f"{name_zh}是常见的无机酸，可提供质子并参与酸碱或氧化还原反应。",
                common_use="实验室试剂、工业清洗或教学示例。",
                safety_note="多数无机酸具有腐蚀性，应按安全技术说明书规范操作。",
                aliases=aliases,
            )
        )
    return records


def organic_records() -> list[dict]:
    records: list[dict] = []

    def add(
        formula: str,
        name_zh: str,
        name_en: str,
        tags: list[str],
        phase: str = "常温常压下为液体或固体",
        summary: str = "",
        common_use: str = "有机合成、溶剂、燃料或教学示例。",
        safety_note: str = "多数有机物具有可燃性，应在通风条件下规范操作。",
        aliases: list[str] | None = None,
    ) -> None:
        records.append(
            base_record(
                record_id=slug(name_en),
                formula=formula,
                name_zh=name_zh,
                name_en=name_en,
                kind="ORGANIC",
                tags=tags,
                phase=phase,
                summary=summary or f"{name_zh}是常见的{tags[0]}，可用于有机化学教学与合成。",
                common_use=common_use,
                safety_note=safety_note,
                aliases=aliases,
            )
        )

    for n in range(1, 31):
        cn = chinese_n(n)
        add(
            f"{carbon(n)}H{2 * n + 2}",
            f"{cn}烷",
            english_chain_name(n, "ane"),
            ["烷烃", "烃类"],
            phase="气态" if n <= 4 else "液态或固态",
        )
    for n in range(2, 21):
        cn = chinese_n(n)
        alkene_zh = f"{cn}烯" if n <= 3 else f"1-{cn}烯"
        add(
            f"{carbon(n)}H{2 * n}",
            alkene_zh,
            english_chain_name(n, "ene"),
            ["烯烃", "烃类"],
            phase="气态" if n <= 4 else "液态或固态",
        )
    for n in range(2, 21):
        cn = chinese_n(n)
        alkyne_zh = f"{cn}炔" if n <= 3 else f"1-{cn}炔"
        add(
            f"{carbon(n)}H{2 * n - 2}",
            alkyne_zh,
            english_chain_name(n, "yne"),
            ["炔烃", "烃类"],
            phase="气态" if n <= 4 else "液态或固态",
        )
    for n in range(1, 21):
        cn = chinese_n(n)
        name_zh = f"{cn}醇" if n <= 2 else f"{cn}-1-醇"
        name_en = f"{english_stem(n).capitalize()}an-1-ol" if n >= 3 else (
            "Methanol" if n == 1 else "Ethanol"
        )
        add(
            f"{carbon(n)}H{2 * n + 1}OH",
            name_zh,
            name_en,
            ["醇", "含氧有机物"],
            common_use="溶剂、燃料、消毒或有机合成原料。",
        )
    for n in range(1, 16):
        cn = chinese_n(n)
        name_en = (
            "Formaldehyde" if n == 1 else
            "Acetaldehyde" if n == 2 else
            f"{english_stem(n).capitalize()}anal"
        )
        add(
            f"{carbon(n)}H{2 * n}O",
            f"{cn}醛",
            name_en,
            ["醛", "含氧有机物"],
            common_use="有机合成中间体、消毒剂或教学示例。",
        )
    for n in range(3, 16):
        cn = chinese_n(n)
        if n == 3:
            name_zh = "丙酮"
            name_en = "Acetone"
        else:
            name_zh = f"{cn}-2-酮"
            name_en = f"{english_stem(n).capitalize()}an-2-one"
        add(
            f"{carbon(n)}H{2 * n}O",
            name_zh,
            name_en,
            ["酮", "含氧有机物"],
            common_use="溶剂和有机合成中间体。",
        )
    for n in range(1, 21):
        cn = chinese_n(n)
        name_en = (
            "Formic acid" if n == 1 else
            "Acetic acid" if n == 2 else
            f"{english_stem(n).capitalize()}anoic acid"
        )
        add(
            f"{carbon(n)}H{2 * n}O2",
            f"{cn}酸",
            name_en,
            ["羧酸", "含氧有机物"],
            common_use="有机合成、食品、清洗或教学示例。",
        )
    for n in range(1, 16):
        cn = chinese_n(n)
        name_en = (
            "Methanamine" if n == 1 else
            "Ethanamine" if n == 2 else
            f"{english_stem(n).capitalize()}an-1-amine"
        )
        add(
            f"{carbon(n)}H{2 * n + 3}N",
            f"{cn}胺",
            name_en,
            ["胺", "含氮有机物"],
            common_use="有机合成中间体、碱性试剂或教学示例。",
            safety_note="胺类常有刺激性气味，应避免吸入蒸气并保持通风。",
        )
    for n in range(1, 11):
        cn = chinese_n(n)
        for halogen, zh, en in [("Cl", "氯", "chloro"), ("Br", "溴", "bromo")]:
            if n == 1:
                chain_zh = f"{zh}甲烷"
            elif n == 2:
                chain_zh = f"{zh}乙烷"
            else:
                chain_zh = f"1-{zh}{cn}烷"
            chain_en = (
                f"{en.capitalize()}methane" if n == 1 else
                f"{en.capitalize()}ethane" if n == 2 else
                f"1-{en.capitalize()}{english_stem(n)}ane"
            )
            add(
                f"{carbon(n)}H{2 * n + 1}{halogen}",
                chain_zh,
                chain_en,
                ["卤代烃", "有机卤化物"],
                phase="气态" if n <= 4 else "液态",
                common_use="溶剂、有机合成中间体或教学示例。",
                safety_note="卤代烃可能具有毒性或环境风险，应在通风条件下处理。",
            )

    aromatic = [
        ("C10H8", "萘", "Naphthalene"),
        ("C10H8", "薁", "Azulene"),
        ("C14H10", "蒽", "Anthracene"),
        ("C14H10", "菲", "Phenanthrene"),
        ("C16H10", "芘", "Pyrene"),
        ("C18H12", "䓛", "Chrysene"),
        ("C20H12", "苝", "Perylene"),
        ("C12H10", "联苯", "Biphenyl"),
        ("C12H10O", "二苯醚", "Diphenyl ether"),
        ("C13H10O", "二苯甲酮", "Benzophenone"),
    ]
    for formula, zh, en in aromatic:
        add(
            formula,
            zh,
            en,
            ["芳香烃", "多环芳烃"],
            phase="固态",
            common_use="有机合成、材料化学与教学示例。",
            safety_note="多环芳烃多数具有毒性或环境持久性，应避免吸入和随意排放。",
        )

    biomolecules = [
        ("C2H5NO2", "甘氨酸", "Glycine", "氨基酸"),
        ("C3H7NO2", "丙氨酸", "Alanine", "氨基酸"),
        ("C3H7NO2", "丝氨酸", "Serine", "氨基酸"),
        ("C4H8N2O3", "天冬酰胺", "Asparagine", "氨基酸"),
        ("C4H9NO3", "苏氨酸", "Threonine", "氨基酸"),
        ("C5H9NO4", "谷氨酸", "Glutamic acid", "氨基酸"),
        ("C5H10N2O3", "谷氨酰胺", "Glutamine", "氨基酸"),
        ("C6H14N4O2", "精氨酸", "Arginine", "氨基酸"),
        ("C6H9N3O2", "组氨酸", "Histidine", "氨基酸"),
        ("C11H12N2O2", "色氨酸", "Tryptophan", "氨基酸"),
        ("C9H11NO2", "苯丙氨酸", "Phenylalanine", "氨基酸"),
        ("C5H11NO2S", "甲硫氨酸", "Methionine", "氨基酸"),
    ]
    for formula, zh, en, tag in biomolecules:
        add(
            formula,
            zh,
            en,
            [tag, "生物分子"],
            phase="固态",
            common_use="生物化学教学、营养与生化实验。",
            safety_note="按生化试剂规范保存和使用。",
        )
    return records


def _canonical_formula(formula: str) -> str:
    return formula.replace(" ", "")


def main() -> None:
    data = json.loads(TARGET.read_text(encoding="utf-8"))
    curated = [
        item for item in data["compounds"]
        if item.get("_generatedBy") != TAG
    ]

    generated: list[dict] = []
    seen_ids = {item["id"] for item in curated}
    seen_pairs = {(item["formula"], item["nameZh"]) for item in curated}
    # Two inorganic records with the same formula are the same substance, so a
    # formula guard removes H2O/HOH-style duplicates. Organic isomers share a
    # formula legitimately, so those rely on id + (formula, name) pair dedupe.
    seen_inorganic_formulas = {
        _canonical_formula(item["formula"])
        for item in curated
        if item["kind"] == "INORGANIC"
    }

    def add_generated(item: dict, inorganic: bool) -> None:
        if item["id"] in seen_ids:
            return
        if (item["formula"], item["nameZh"]) in seen_pairs:
            return
        canonical = _canonical_formula(item["formula"])
        if inorganic and canonical in seen_inorganic_formulas:
            return
        seen_ids.add(item["id"])
        seen_pairs.add((item["formula"], item["nameZh"]))
        if inorganic:
            seen_inorganic_formulas.add(canonical)
        generated.append(item)

    for item in inorganic_records() + acid_records():
        add_generated(item, inorganic=True)
    for item in organic_records():
        add_generated(item, inorganic=False)

    compounds = curated + generated
    data["compounds"] = compounds
    data["metadata"] = {
        "version": 3,
        "generated": "2026-12-06",
        "scope": (
            f"{len(compounds)} 种有机与无机物质的离线参考索引："
            "精编常见物质 + 系统化酸碱盐离子化合物 + 主要有机同系列"
        ),
        "revisionNote": (
            "保留 92 条精编条目，并按常见金属/酸根离子对与有机同系列系统化扩充；"
            "生成条目只含可由化学式直接推导的名称与教学说明，不含实验物性或热力学数值。"
        ),
        "license": "TBD - 项目尚未声明内容许可证；在完成权利审查前不得将该文件作为已授权数据集再分发。",
        "sources": data["metadata"].get("sources", []),
        "generationMethod": "scripts/generate_compound_library.py",
    }
    TARGET.write_text(
        json.dumps(data, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print(
        f"curated={len(curated)} generated={len(generated)} total={len(compounds)} "
        f"inorganic={sum(c['kind'] == 'INORGANIC' for c in compounds)} "
        f"organic={sum(c['kind'] == 'ORGANIC' for c in compounds)}"
    )


if __name__ == "__main__":
    main()
