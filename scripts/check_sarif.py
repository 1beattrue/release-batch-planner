import json
import pathlib
import sys

paths = list(pathlib.Path(sys.argv[1]).glob("*.sarif"))
assert paths, "SAST did not produce SARIF results"
findings = sum(len(run.get("results", [])) for path in paths for run in json.loads(path.read_text()).get("runs", []))
print(f"CodeQL findings: {findings}")
assert findings == 0, "Resolve CodeQL findings before publication"
