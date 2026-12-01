from __future__ import annotations

import hashlib
import json
import os
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "convert_legacy_notes.py"


class ConvertLegacyNotesTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)

    def tearDown(self) -> None:
        self.temp.cleanup()

    def create_database(self, rows: list[tuple[str, str]], timestamp: bool = False) -> Path:
        path = self.root / "user_notes.db"
        connection = sqlite3.connect(path)
        try:
            timestamp_column = ", timestamp INTEGER" if timestamp else ""
            connection.execute(
                f"""
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    element_number TEXT,
                    text TEXT{timestamp_column}
                )
                """
            )
            for row in rows:
                if timestamp:
                    connection.execute(
                        "INSERT INTO notes(element_number, text, timestamp) VALUES (?, ?, ?)",
                        row,
                    )
                else:
                    connection.execute(
                        "INSERT INTO notes(element_number, text) VALUES (?, ?)",
                        row,
                    )
            connection.commit()
        finally:
            connection.close()
        return path

    def run_converter(self, *args: str) -> subprocess.CompletedProcess[str]:
        environment = os.environ.copy()
        environment["PYTHONIOENCODING"] = "utf-8"
        return subprocess.run(
            [sys.executable, "-B", str(SCRIPT), *args],
            cwd=self.root,
            env=environment,
            text=True,
            encoding="utf-8",
            capture_output=True,
            check=False,
        )

    def test_converter_picks_latest_duplicate_and_preserves_source_hash(self) -> None:
        source = self.create_database(
            [
                ("26", "旧铁笔记"),
                ("26", "新铁笔记"),
                ("1", "氢笔记"),
            ]
        )
        output = self.root / "migration.json"
        source_hash = hashlib.sha256(source.read_bytes()).hexdigest()

        result = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
            "--timestamp-ms",
            "1700000000000",
        )

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(source_hash, hashlib.sha256(source.read_bytes()).hexdigest())
        backup = json.loads(output.read_text(encoding="utf-8"))
        self.assertEqual("periodic-table-maintain-backup", backup["format"])
        self.assertEqual([1, 26], [note["elementNumber"] for note in backup["notes"]])
        self.assertEqual("新铁笔记", backup["notes"][1]["text"])
        self.assertEqual(1700000000000, backup["notes"][1]["updatedAtEpochMs"])

    def test_zero_based_elements_can_be_converted_explicitly(self) -> None:
        source = self.create_database([("0", "氢笔记")])
        output = self.root / "migration.json"

        result = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
            "--element-offset",
            "1",
        )

        self.assertEqual(0, result.returncode, result.stderr)
        backup = json.loads(output.read_text(encoding="utf-8"))
        self.assertEqual(1, backup["notes"][0]["elementNumber"])

    def test_base_backup_preserves_favorites_preferences_and_base_wins_when_newer(self) -> None:
        source = self.create_database([("26", "旧铁笔记"), ("1", "氢旧笔记")])
        base = {
            "format": "periodic-table-maintain-backup",
            "version": 1,
            "exportedAtEpochMs": 1700000100000,
            "favorites": [79],
            "notes": [
                {
                    "elementNumber": 26,
                    "text": "较新的维护版铁笔记",
                    "updatedAtEpochMs": 1800000000000,
                }
            ],
            "preferences": {"theme_mode": "dark", "prefer_grid": "false"},
        }
        base_path = self.root / "base.json"
        base_path.write_text(json.dumps(base, ensure_ascii=False), encoding="utf-8")
        output = self.root / "migration.json"

        result = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
            "--base-backup",
            str(base_path),
            "--timestamp-ms",
            "1700000000000",
        )

        self.assertEqual(0, result.returncode, result.stderr)
        merged = json.loads(output.read_text(encoding="utf-8"))
        self.assertEqual([79], merged["favorites"])
        self.assertEqual("dark", merged["preferences"]["theme_mode"])
        notes = {note["elementNumber"]: note for note in merged["notes"]}
        self.assertEqual("较新的维护版铁笔记", notes[26]["text"])
        self.assertEqual("氢旧笔记", notes[1]["text"])

    def test_invalid_element_fails_closed_without_output(self) -> None:
        source = self.create_database([("119", "越界笔记")])
        output = self.root / "migration.json"

        result = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
        )

        self.assertEqual(2, result.returncode)
        self.assertIn("超出 1..118", result.stderr)
        self.assertFalse(output.exists())

    def test_nonempty_wal_is_refused(self) -> None:
        source = self.create_database([("1", "氢笔记")])
        source.with_name(source.name + "-wal").write_bytes(b"not-a-real-wal")
        output = self.root / "migration.json"

        result = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
        )

        self.assertEqual(2, result.returncode)
        self.assertIn("SQLite 活动文件", result.stderr)
        self.assertFalse(output.exists())

    def test_existing_output_requires_force_and_is_replaced_atomically(self) -> None:
        source = self.create_database([("1", "氢笔记")])
        output = self.root / "migration.json"
        output.write_text("old", encoding="utf-8")

        rejected = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
        )
        self.assertEqual(2, rejected.returncode)
        self.assertEqual("old", output.read_text(encoding="utf-8"))

        accepted = self.run_converter(
            "--source",
            str(source),
            "--output",
            str(output),
            "--force",
        )
        self.assertEqual(0, accepted.returncode, accepted.stderr)
        self.assertEqual("periodic-table-maintain-backup", json.loads(
            output.read_text(encoding="utf-8")
        )["format"])
        self.assertEqual([], list(self.root.glob(".*.tmp")))


if __name__ == "__main__":
    unittest.main()
