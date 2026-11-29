#!/usr/bin/env python3
"""Exercise the same CLI contract for a local JAR and a pulled container."""
import subprocess
import sys

command = sys.argv[1:]
if command and command[0] == "--":
    command = command[1:]
if not command:
    raise SystemExit("Usage: python3 scripts/smoke.py -- <command> [arguments]")
cases = [
    (["1.0.0", "10", "3"], 0, "Release: 1.0.0\nReplicas: 10\nBatch size: 3\nBatches: [3, 3, 3, 1]\n"),
    (["2.1.0", "12", "4"], 0, "Release: 2.1.0\nReplicas: 12\nBatch size: 4\nBatches: [4, 4, 4]\n"),
    (["0.0.0", "1", "1"], 0, "Release: 0.0.0\nReplicas: 1\nBatch size: 1\nBatches: [1]\n"),
    ([], 2, "Usage:"),
    (["v1.0.0", "10", "3"], 2, "ERROR:"),
    (["1.0.0", "0", "1"], 2, "ERROR:"),
    (["1.0.0", "10", "11"], 2, "ERROR:"),
    (["1.0.0", "abc", "1"], 2, "ERROR:"),
]
for args, code, expected in cases:
    result = subprocess.run(command + args, capture_output=True, text=True, timeout=60)
    assert result.returncode == code, (args, result.returncode, result.stderr)
    if code == 0:
        assert result.stdout.replace("\r\n", "\n") == expected, (args, result.stdout)
        assert result.stderr == "", (args, result.stderr)
    else:
        assert result.stdout == "", (args, result.stdout)
        assert result.stderr.startswith(expected), (args, result.stderr)
    print("PASS:", args, "exit", code)
print(f"Smoke checks: {len(cases)}/{len(cases)} passed")
