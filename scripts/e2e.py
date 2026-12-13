import argparse
import http.client
import json
import pathlib
import time
import urllib.parse
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("--base-url", default="http://127.0.0.1:8080")
parser.add_argument("--report", default="target/e2e-results.xml")
args = parser.parse_args()
url = urllib.parse.urlsplit(args.base_url)
assert url.scheme in ("http", "https")
connection_type = http.client.HTTPSConnection if url.scheme == "https" else http.client.HTTPConnection
cases = [
    ("remainder", {"version": "1.0.0", "replicas": 10, "batchSize": 3}, 200, [3, 3, 3, 1]),
    ("exact batches", {"version": "2.1.0", "replicas": 12, "batchSize": 4}, 200, [4, 4, 4]),
    ("minimum", {"version": "0.0.0", "replicas": 1, "batchSize": 1}, 200, [1]),
    ("maximum", {"version": "1.0.0", "replicas": 10000, "batchSize": 10000}, 200, [10000]),
    ("invalid version", {"version": "01.0.0", "replicas": 10, "batchSize": 3}, 400, None),
    ("invalid replicas", {"version": "1.0.0", "replicas": 0, "batchSize": 3}, 400, None),
    ("invalid batch", {"version": "1.0.0", "replicas": 10, "batchSize": 11}, 400, None),
    ("missing fields", {}, 400, None),
    ("malformed JSON", "{", 400, None),
]
suite = ET.Element("testsuite", name="container-http-e2e", tests=str(len(cases)), failures="0")
failures = 0
for name, payload, expected_status, batches in cases:
    started = time.monotonic()
    connection = connection_type(url.hostname, url.port, timeout=15)
    connection.request("POST", url.path.rstrip("/") + "/api/plans", body=payload if isinstance(payload, str) else json.dumps(payload), headers={"Content-Type": "application/json"})
    response = connection.getresponse()
    data = json.loads(response.read())
    connection.close()
    valid = response.status == expected_status
    if batches is not None:
        valid = valid and data.get("batches") == batches and data.get("replicas") == payload["replicas"] and data.get("version") == payload["version"] and data.get("batchSize") == payload["batchSize"]
    else:
        valid = valid and bool(data.get("error"))
    case = ET.SubElement(suite, "testcase", name=name, classname="API", time=f"{time.monotonic() - started:.3f}")
    if not valid:
        failures += 1
        ET.SubElement(case, "failure", message=f"Unexpected status or response: {response.status}").text = json.dumps(data)
    print(f"{'PASS' if valid else 'FAIL'}: {name}")
suite.set("failures", str(failures))
report = pathlib.Path(args.report)
report.parent.mkdir(parents=True, exist_ok=True)
ET.ElementTree(suite).write(report, encoding="utf-8", xml_declaration=True)
assert failures == 0, f"{failures} E2E scenarios failed"
print(f"{len(cases)} HTTP E2E scenarios passed")
