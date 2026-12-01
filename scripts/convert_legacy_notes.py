#!/usr/bin/env python3
"""Convert the original APK user_notes.db into a maintain-version backup.

The source database is opened read-only and is never modified. The generated
JSON follows periodic-table-maintain-backup version 1. If --base-backup is
provided, its favorites, preferences and non-conflicting notes are preserved.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sqlite3
import sys
import time
import uuid
from contextlib import closing
from pathlib import Path
from typing import Any

MAX_INPUT_BYTES = 64 * 1024 * 1024
MAX_BACKUP_BYTES = 32 * 1024 * 1024
MAX_NOTE_BYTES = 8 * 1024 * 1024
MAX_TIMESTAMP_MS = 253_402_300_799_999
BACKUP_FORMAT = "periodic-table-maintain-backup"
BACKUP_VERSION = 1
INTEGER_TEXT = re.compile(r"[0-9]+")
ROOT_FIELDS = {
    "format",
    "version",
    "exportedAtEpochMs",
    "favorites",
    "notes",
    "preferences",
}
NOTE_FIELDS = {"elementNumber", "text", "updatedAtEpochMs"}


class ConversionError(RuntimeError):
    pass


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for chunk in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def require_regular_file(path: Path, label: str, max_bytes: int) -> Path:
    resolved = path.expanduser().resolve(strict=True)
    if not resolved.is_file():
        raise ConversionError(f"{label}不是普通文件：{resolved}")
    size = resolved.stat().st_size
    if size > max_bytes:
        raise ConversionError(
            f"{label}为 {size} 字节，超过 {max_bytes // (1024 * 1024)} MiB 上限"
        )
    return resolved


def ensure_quiescent_database(path: Path) -> None:
    for suffix in ("-wal", "-shm", "-journal"):
        sidecar = path.with_name(path.name + suffix)
        if sidecar.exists() and sidecar.stat().st_size > 0:
            raise ConversionError(
                "检测到非空的 SQLite 活动文件 "
                f"{sidecar.name}。请先彻底停止原应用，再复制已关闭的 user_notes.db；"
                "不要在应用运行中转换。"
            )


def utf8_size(value: str, label: str) -> int:
    try:
        return len(value.encode("utf-8", errors="strict"))
    except UnicodeEncodeError as error:
        raise ConversionError(f"{label}包含未配对的 UTF-16 代理字符") from error


def open_read_only(path: Path) -> sqlite3.Connection:
    uri = f"{path.as_uri()}?mode=ro&immutable=1"
    connection = sqlite3.connect(uri, uri=True)
    connection.row_factory = sqlite3.Row
    return connection


def table_columns(connection: sqlite3.Connection) -> dict[str, str]:
    columns: dict[str, str] = {}
    for row in connection.execute("PRAGMA table_info(notes)"):
        columns[str(row["name"])] = str(row["type"] or "")
    if "element_number" not in columns or "text" not in columns:
        raise ConversionError(
            "notes 表缺少 element_number 或 text 列；为避免猜测字段，转换已停止"
        )
    return columns


def parse_element_number(raw: Any, row_number: int, offset: int) -> int:
    text = str(raw).strip()
    if not INTEGER_TEXT.fullmatch(text):
        raise ConversionError(f"notes 第 {row_number} 行的元素编号不是非负整数")
    number = int(text) + offset
    if number not in range(1, 119):
        raise ConversionError(
            f"notes 第 {row_number} 行的元素编号换算后为 {number}，超出 1..118"
        )
    return number


def read_legacy_notes(
    source: Path,
    offset: int,
    timestamp_override: int | None,
) -> list[dict[str, Any]]:
    with closing(open_read_only(source)) as connection:
        columns = table_columns(connection)
        order_column = "_id" if "_id" in columns else "rowid"
        timestamp_column = "timestamp" if "timestamp" in columns else None
        timestamp_expression = (
            f"CAST({timestamp_column} AS INTEGER)"
            if timestamp_column is not None
            else "0"
        )
        query = f"""
            SELECT rowid AS source_rowid,
                   {order_column} AS source_order,
                   element_number,
                   text,
                   {timestamp_expression} AS source_timestamp
            FROM notes
            ORDER BY source_rowid
        """
        selected: dict[int, tuple[tuple[int, int, int], str, int, int]] = {}
        for row_number, row in enumerate(connection.execute(query), start=1):
            raw_text = row["text"]
            if raw_text is None:
                text = ""
            elif isinstance(raw_text, bytes):
                try:
                    text = raw_text.decode("utf-8")
                except UnicodeDecodeError as error:
                    raise ConversionError(
                        f"notes 第 {row_number} 行不是有效 UTF-8 文本"
                    ) from error
            else:
                text = str(raw_text)
            if text.strip() == "":
                continue
            if utf8_size(text, f"notes 第 {row_number} 行") > MAX_NOTE_BYTES:
                raise ConversionError(f"notes 第 {row_number} 行超过单条 8 MiB 上限")
            element_number = parse_element_number(
                row["element_number"], row_number, offset
            )
            source_rowid = int(row["source_rowid"])
            source_order = int(row["source_order"])
            source_timestamp = int(row["source_timestamp"] or 0)
            ordering = (source_timestamp, source_order, source_rowid)
            selected[element_number] = (
                ordering,
                text,
                source_rowid,
                source_timestamp,
            )

    fallback_timestamp = timestamp_override
    if fallback_timestamp is None:
        fallback_timestamp = min(
            int(source.stat().st_mtime * 1000),
            MAX_TIMESTAMP_MS,
        )
    notes: list[dict[str, Any]] = []
    for element_number in sorted(selected):
        _, text, source_rowid, source_timestamp = selected[element_number]
        updated_at = source_timestamp if source_timestamp > 0 else fallback_timestamp
        if updated_at < 0 or updated_at > MAX_TIMESTAMP_MS:
            raise ConversionError(
                f"元素 {element_number} 的笔记时间超出合理范围"
            )
        notes.append(
            {
                "elementNumber": element_number,
                "text": text,
                "updatedAtEpochMs": updated_at,
                "_sourceRowId": source_rowid,
            }
        )
    return notes


def reject_duplicate_json_keys(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for key, value in pairs:
        if key in result:
            raise ConversionError(f"基准备份 JSON 存在重复键：{key}")
        result[key] = value
    return result


def validate_base_note(note: Any, index: int) -> None:
    if not isinstance(note, dict) or set(note) != NOTE_FIELDS:
        raise ConversionError(f"基准备份 notes[{index}] 字段无效")
    number = note["elementNumber"]
    text = note["text"]
    updated_at = note["updatedAtEpochMs"]
    if not isinstance(number, int) or isinstance(number, bool) or number not in range(1, 119):
        raise ConversionError(f"基准备份 notes[{index}] 元素编号超出范围")
    if not isinstance(text, str) or not text.strip():
        raise ConversionError(f"基准备份 notes[{index}] 正文为空")
    if utf8_size(text, f"基准备份 notes[{index}] 正文") > MAX_NOTE_BYTES:
        raise ConversionError(f"基准备份 notes[{index}] 正文超过 8 MiB")
    if (
        not isinstance(updated_at, int)
        or isinstance(updated_at, bool)
        or not 0 <= updated_at <= MAX_TIMESTAMP_MS
    ):
        raise ConversionError(f"基准备份 notes[{index}] 时间无效")


def load_base_backup(path: Path) -> dict[str, Any]:
    resolved = require_regular_file(path, "基准备份文件", MAX_BACKUP_BYTES)
    payload = resolved.read_bytes()
    try:
        root = json.loads(
            payload.decode("utf-8-sig"),
            object_pairs_hook=reject_duplicate_json_keys,
        )
    except (UnicodeDecodeError, json.JSONDecodeError) as error:
        raise ConversionError("基准备份不是有效的 UTF-8 JSON") from error
    if not isinstance(root, dict) or set(root) != ROOT_FIELDS:
        raise ConversionError("基准备份根字段不完整或包含未知字段")
    if root["format"] != BACKUP_FORMAT or root["version"] != BACKUP_VERSION:
        raise ConversionError("基准备份格式或版本不受支持")
    exported_at = root["exportedAtEpochMs"]
    if (
        not isinstance(exported_at, int)
        or isinstance(exported_at, bool)
        or not 0 <= exported_at <= MAX_TIMESTAMP_MS
    ):
        raise ConversionError("基准备份导出时间无效")
    if not isinstance(root["favorites"], list):
        raise ConversionError("基准备份 favorites 必须是数组")
    favorites = root["favorites"]
    if len(favorites) > 118 or any(
        not isinstance(number, int)
        or isinstance(number, bool)
        or number not in range(1, 119)
        for number in favorites
    ):
        raise ConversionError("基准备份收藏编号无效")
    if len(favorites) != len(set(favorites)):
        raise ConversionError("基准备份收藏编号重复")
    if not isinstance(root["notes"], list) or len(root["notes"]) > 118:
        raise ConversionError("基准备份 notes 必须是数组")
    note_numbers: set[int] = set()
    for index, note in enumerate(root["notes"]):
        validate_base_note(note, index)
        number = note["elementNumber"]
        if number in note_numbers:
            raise ConversionError("基准备份笔记元素编号重复")
        note_numbers.add(number)
    if not isinstance(root["preferences"], dict):
        raise ConversionError("基准备份 preferences 必须是对象")
    if len(root["preferences"]) > 128:
        raise ConversionError("基准备份偏好设置记录过多")
    for key, value in root["preferences"].items():
        if (
            not isinstance(key, str)
            or not key.strip()
            or utf8_size(key, "基准备份偏好键") > 128
            or not isinstance(value, str)
            or utf8_size(value, "基准备份偏好值") > 4096
        ):
            raise ConversionError("基准备份偏好设置键值无效")
    total_records = len(favorites) + len(root["notes"]) + len(root["preferences"])
    if total_records > 364:
        raise ConversionError("基准备份记录总数过多")
    return root


def merge_notes(
    legacy_notes: list[dict[str, Any]],
    base: dict[str, Any] | None,
    conflict_policy: str,
) -> tuple[list[dict[str, Any]], set[int], dict[str, Any]]:
    notes_by_element: dict[int, dict[str, Any]] = {}
    favorites: set[int] = set()
    preferences: dict[str, Any] = {}
    if base is not None:
        favorites = {int(number) for number in base["favorites"]}
        preferences = dict(base["preferences"])
        for note in base["notes"]:
            number = int(note["elementNumber"])
            notes_by_element[number] = {
                "elementNumber": number,
                "text": str(note["text"]),
                "updatedAtEpochMs": int(note["updatedAtEpochMs"]),
            }

    for note in legacy_notes:
        number = int(note["elementNumber"])
        clean_note = {
            "elementNumber": number,
            "text": str(note["text"]),
            "updatedAtEpochMs": int(note["updatedAtEpochMs"]),
        }
        existing = notes_by_element.get(number)
        if existing is None:
            notes_by_element[number] = clean_note
        elif conflict_policy == "legacy":
            notes_by_element[number] = clean_note
        elif conflict_policy == "newest":
            if clean_note["updatedAtEpochMs"] >= existing["updatedAtEpochMs"]:
                notes_by_element[number] = clean_note

    return [notes_by_element[key] for key in sorted(notes_by_element)], favorites, preferences


def build_backup(
    notes: list[dict[str, Any]],
    favorites: set[int],
    preferences: dict[str, Any],
    exported_at: int,
) -> dict[str, Any]:
    return {
        "format": BACKUP_FORMAT,
        "version": BACKUP_VERSION,
        "exportedAtEpochMs": exported_at,
        "favorites": sorted(favorites),
        "notes": notes,
        "preferences": preferences,
    }


def encode_backup(backup: dict[str, Any]) -> bytes:
    try:
        payload = json.dumps(
            backup,
            ensure_ascii=False,
            allow_nan=False,
            separators=(",", ":"),
        ).encode("utf-8")
    except (TypeError, ValueError, UnicodeEncodeError) as error:
        raise ConversionError("生成备份 JSON 失败") from error
    if len(payload) > MAX_BACKUP_BYTES:
        raise ConversionError("生成的备份超过 32 MiB UTF-8 上限")
    return payload


def atomic_write(output: Path, payload: bytes, force: bool) -> None:
    parent = output.parent.expanduser().resolve(strict=True)
    target = parent / output.name
    if target.exists() and not force:
        raise ConversionError("输出文件已存在；确认后再使用 --force")
    temporary = parent / f".{target.name}.{uuid.uuid4().hex}.tmp"
    try:
        with temporary.open("xb") as destination:
            destination.write(payload)
            destination.flush()
            os.fsync(destination.fileno())
        if temporary.read_bytes() != payload:
            raise ConversionError("输出文件回读校验失败")
        os.replace(temporary, target)
    finally:
        if temporary.exists():
            temporary.unlink()


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="只读转换原版 user_notes.db 为维护版 JSON 备份",
    )
    parser.add_argument("--source", required=True, type=Path, help="user_notes.db 路径")
    parser.add_argument("--output", required=True, type=Path, help="新备份 JSON 路径")
    parser.add_argument(
        "--base-backup",
        type=Path,
        help="可选：维护版现有备份；保留其收藏、偏好和非冲突笔记",
    )
    parser.add_argument(
        "--element-offset",
        type=int,
        choices=(0, 1),
        default=0,
        help="额外加到元素编号上的偏移；原版 1..118 使用 0，0..117 使用 1",
    )
    parser.add_argument(
        "--timestamp-ms",
        type=int,
        help="旧库没有 timestamp 时使用的导出时间戳；默认取源文件修改时间",
    )
    parser.add_argument(
        "--conflict-policy",
        choices=("newest", "legacy", "base"),
        default="newest",
        help="同一元素在基准备份与旧库均有笔记时的取舍",
    )
    parser.add_argument("--force", action="store_true", help="允许覆盖已存在输出")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if hasattr(sys.stderr, "reconfigure"):
        sys.stderr.reconfigure(encoding="utf-8")
    args = parse_args(sys.argv[1:] if argv is None else argv)
    try:
        source = require_regular_file(args.source, "旧笔记数据库", MAX_INPUT_BYTES)
        ensure_quiescent_database(source)
        output = args.output.expanduser().resolve()
        if output == source:
            raise ConversionError("输出文件不能与旧数据库相同")
        if args.timestamp_ms is not None and not (
            0 <= args.timestamp_ms <= MAX_TIMESTAMP_MS
        ):
            raise ConversionError("--timestamp-ms 超出合理时间范围")
        source_hash_before = sha256_file(source)
        base = load_base_backup(args.base_backup) if args.base_backup else None
        legacy_notes = read_legacy_notes(
            source,
            args.element_offset,
            args.timestamp_ms,
        )
        merged, favorites, preferences = merge_notes(
            legacy_notes,
            base,
            args.conflict_policy,
        )
        exported_at = min(max(int(time.time() * 1000), 0), MAX_TIMESTAMP_MS)
        payload = encode_backup(build_backup(merged, favorites, preferences, exported_at))
        if sha256_file(source) != source_hash_before:
            raise ConversionError("旧数据库在转换过程中发生变化；已拒绝输出")
        atomic_write(output, payload, args.force)
    except (ConversionError, OSError, sqlite3.Error) as error:
        print(f"转换失败：{error}", file=sys.stderr)
        return 2

    legacy_count = len(legacy_notes)
    merged_count = len(merged)
    print(f"已读取旧版笔记 {legacy_count} 条；输出共 {merged_count} 条笔记。")
    print(f"输出：{output}")
    print(f"输出 SHA-256：{hashlib.sha256(payload).hexdigest()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
