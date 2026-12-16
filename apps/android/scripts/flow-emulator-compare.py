"""Compare default, disposable API 34 installs. Never run against a physical device."""

import argparse
import json
import re
import statistics
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

SERIAL = "emulator-5560"
PACKAGE = "com.learningos.quiz.debug.features.motion"
COMPONENT = f"{PACKAGE}/com.yiqiu.shirohaquiz.DefaultLauncher"


def adb(*args, binary=False):
    return subprocess.check_output(
        ("adb", "-s", SERIAL, *args), text=not binary, timeout=40
    )


def find_bounds(xml, label):
    coordinates = []
    for node in ET.fromstring(xml).iter("node"):
        if label not in (node.get("text"), node.get("content-desc")):
            continue
        rect = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if rect:
            x1, y1, x2, y2 = map(int, rect.groups())
            if x2 > x1 and y2 > y1:
                coordinates.append(((x1 + x2) // 2, (y1 + y2) // 2))
    if coordinates:
        return max(coordinates, key=lambda point: point[1])
    raise RuntimeError(f"Navigation item not visible: {label}")


def launch():
    output = adb("shell", "am", "start", "-W", "-a", "android.intent.action.MAIN",
                 "-c", "android.intent.category.LAUNCHER", "-n", COMPONENT)
    if not re.search(r"^Status: ok\s*$", output, re.M) or "Error:" in output:
        raise RuntimeError(output)
    def ms(key):
        match = re.search(rf"^{key}: (\d+)", output, re.M)
        return int(match[1]) if match else None
    return {"this_ms": ms("ThisTime"), "total_ms": ms("TotalTime"),
            "wait_ms": ms("WaitTime"), "raw": output}


def screenshot(path):
    image = adb("exec-out", "screencap", "-p", binary=True)
    if not image.startswith(b"\x89PNG\r\n\x1a\n"):
        raise RuntimeError("Did not receive PNG screenshot")
    path.write_bytes(image)


def compare(apk, output):
    output.mkdir()
    adb("install", "-r", str(apk.resolve()))
    # Destructive only to the disposable emulator and this exact app, not personal data.
    if "Success" not in adb("shell", "pm", "clear", PACKAGE):
        raise RuntimeError(f"Unable to reset emulator app {PACKAGE}")
    launch()  # Unmeasured install warm-up; subsequent cold starts are process-cold.
    samples = {"cold_process": [], "hot_background": []}
    for _ in range(5):
        adb("shell", "am", "force-stop", PACKAGE)
        samples["cold_process"].append(launch())
        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(0.7)
        samples["hot_background"].append(launch())
    (output / "startup.json").write_text(json.dumps(samples, indent=2))
    (output / "mem-before-navigation.txt").write_text(adb("shell", "dumpsys", "meminfo", PACKAGE))
    time.sleep(0.5)
    screenshot(output / "home.png")

    adb("shell", "uiautomator", "dump", "/sdcard/flow.xml")
    xml = adb("shell", "cat", "/sdcard/flow.xml")
    positions = {label: find_bounds(xml, label) for label in ("学习", "题库", "统计", "我的")}
    if max(y for _, y in positions.values()) - min(y for _, y in positions.values()) > 80:
        raise RuntimeError("Tab labels were not found on a common bottom bar")
    def tap(label):
        x, y = positions[label]
        adb("shell", "input", "tap", str(x), str(y))

    for label, name in (("题库", "banks"), ("统计", "stats"), ("我的", "me")):
        tap(label)
        time.sleep(0.45)
        screenshot(output / f"{name}.png")
    adb("shell", "dumpsys", "gfxinfo", PACKAGE, "reset")
    for _ in range(4):
        for label in ("学习", "题库", "统计", "我的"):
            tap(label)
    time.sleep(0.5)
    (output / "navigation-gfxinfo.txt").write_text(adb("shell", "dumpsys", "gfxinfo", PACKAGE, "framestats"))
    (output / "mem-after-navigation.txt").write_text(adb("shell", "dumpsys", "meminfo", PACKAGE))
    return {kind: {"total_ms_median": statistics.median(totals) if totals else None,
                   "wait_ms_median": statistics.median(waits) if waits else None}
            for kind, records in samples.items()
            for totals, waits in [([s["total_ms"] for s in records if s["total_ms"] is not None],
                                    [s["wait_ms"] for s in records if s["wait_ms"] is not None])]}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--baseline", type=Path, required=True)
    parser.add_argument("--candidate", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    if adb("shell", "getprop", "ro.kernel.qemu").strip() != "1" or adb(
        "shell", "getprop", "ro.build.version.sdk"
    ).strip() != "34":
        raise RuntimeError(f"{SERIAL} is not the requested isolated API 34 emulator")
    summary = {
        "scope": "API 34 emulator debug builds, default data, 5 repeats, cold process/hot background. am start timings are not TTFD.",
        "not_tested": "Physical hardware, 100 questions, 30-minute run, rich media, large imported banks, device storage latency.",
    }
    for label in ("baseline", "candidate"):
        summary[label] = compare(getattr(args, label), args.out / label)
        (args.out / "summary.json").write_text(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
