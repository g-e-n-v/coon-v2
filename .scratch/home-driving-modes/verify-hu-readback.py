import argparse
import subprocess
import xml.etree.ElementTree as ElementTree
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--serial", required=True)
parser.add_argument("--output", type=Path, required=True)
args = parser.parse_args()
args.output.mkdir(parents=True, exist_ok=True)


def adb(*command):
    return subprocess.check_output(["adb", "-s", args.serial, *command], timeout=30)


adb("shell", "uiautomator", "dump", "/data/local/tmp/coon-modes-verification.xml")
xml = adb("exec-out", "cat", "/data/local/tmp/coon-modes-verification.xml")
args.output.joinpath("ui.xml").write_bytes(xml)
args.output.joinpath("screen.png").write_bytes(adb("exec-out", "screencap", "-p"))
root = ElementTree.fromstring(xml)
assert any(node.get("package") == "app.coon" for node in root.iter("node")), "Coon is not visible"
for label in ("Chế độ lái", "Chế độ vô lăng"):
    nodes = [node for node in root.iter("node") if node.get("content-desc", "").startswith(label + ":")]
    values = [(node.get("text"), node.get("checked"), node.get("enabled")) for node in nodes]
    print(label, values, flush=True)
    assert len(nodes) == 4, f"{label}: expected four mode options"
    assert sum(node.get("checked") == "true" for node in nodes) == 1, f"{label}: no confirmed vehicle mode"
    assert all(node.get("enabled") == "true" for node in nodes), f"{label}: unavailable or pending"
args.output.joinpath("screen.png").write_bytes(adb("exec-out", "screencap", "-p"))
print("PASS: both pickers show one confirmed mode and are available; no mode writes performed")
