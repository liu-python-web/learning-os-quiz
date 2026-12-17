"""Disposable API 34 UI smoke using a same-runner old/new debug-signing pair."""
import argparse
import importlib.util
import json
from pathlib import Path

module = importlib.util.spec_from_file_location("knowledge_smoke", Path(__file__).with_name("knowledge-emulator.py"))
smoke = importlib.util.module_from_spec(module)
module.loader.exec_module(smoke)
parser = argparse.ArgumentParser()
for key in ("baseline", "candidate", "out"):
    parser.add_argument("--" + key, type=Path, required=True)
args = parser.parse_args()
smoke.out, smoke.serial = args.out, "emulator-5560"
args.out.mkdir(parents=True, exist_ok=False)
if (smoke.shell("getprop", "ro.kernel.qemu") != "1"
        or smoke.shell("getprop", "ro.build.version.sdk") != "34"
        or smoke.shell("pm", "path", smoke.PKG, check=False).startswith("package:")):
    raise RuntimeError("Requires a clean isolated API 34 emulator")
smoke.w, smoke.h = 1080, 2160
smoke.results = {}


def same_runner_upgrade():
    if "Success" not in smoke.install(args.baseline) or smoke.installed_version() != 18:
        raise RuntimeError("Could not install comparison V2.1.1 build")
    smoke.seed()
    smoke.launch()
    smoke.open_notes()
    smoke.locate(smoke.LEGACY, 3)
    smoke.shell("am", "force-stop", smoke.PKG)
    if "Success" not in smoke.install(args.candidate, True) or smoke.installed_version() != 19:
        raise RuntimeError("Same-runner upgrade to code 19 failed")
    smoke.launch()
    smoke.open_notes()
    smoke.locate(smoke.LEGACY, 3)
    smoke.screenshot("01-v211-note-retained")
    return "Rebuilt V2.1.1 → V2.1.2 on Android API 34; synthetic legacy note retained. Does not certify distributed V2.1.1 APK."


def chapter_entry():
    smoke.launch()
    smoke.tap("题库")
    smoke.tap("FlowUIBank", 2)
    smoke.tap("按章节练习", 2)
    smoke.tap("Limits")
    smoke.locate("符合条件：1 题")
    smoke.screenshot("02-chapter")
    smoke.tap("新开章节练习")
    smoke.locate("Flow UI practice fixture", 3)
    smoke.screenshot("03-chapter-question")
    return "Found imported Limits chapter, started the real one-question session."


def local_update_entry():
    smoke.launch()
    smoke.tap("我的")
    # Exact label may be split into icon description and visible text.
    smoke.tap("关于", 6)
    smoke.tap("检查更新", 4)
    smoke.locate("尚未配置在线更新源")
    smoke.locate("官方 SHA-256")
    smoke.screenshot("04-local-update")
    return "Offline local update entry opens. No online source or installation invoked."


for case in (same_runner_upgrade, chapter_entry, local_update_entry):
    if case is not same_runner_upgrade and not smoke.results["same_runner_upgrade"]["passed"]:
        break
    smoke.run(case)
(args.out / "results.json").write_text(json.dumps(smoke.results, ensure_ascii=False, indent=2))
if len(smoke.results) != 3 or any(not x["passed"] for x in smoke.results.values()):
    raise SystemExit(1)
