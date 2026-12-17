"""Verify coexistence of the exact distributed old APK and the new preview, on isolated API 34."""
import argparse
import importlib.util
import json
from pathlib import Path

spec = importlib.util.spec_from_file_location("quiz_ui", Path(__file__).with_name("knowledge-emulator.py"))
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)
p = argparse.ArgumentParser()
for key in ("old", "preview", "out"):
    p.add_argument("--"+key, type=Path, required=True)
args = p.parse_args()
ui.out, ui.serial, ui.w, ui.h = args.out, "emulator-5560", 1080, 2160
args.out.mkdir(parents=True, exist_ok=False)
old = "com.learningos.quiz.debug.features.motion"
preview = old + ".sidebyside"


def target(package):
    ui.PKG = package
    ui.MAIN = f"{package}/com.yiqiu.shirohaquiz.DefaultLauncher"


if ui.shell("getprop", "ro.kernel.qemu") != "1" or ui.shell("getprop", "ro.build.version.sdk") != "34":
    raise RuntimeError("Use only the clean Android API 34 emulator")
if any(ui.shell("pm", "path", package, check=False).startswith("package:") for package in (old, preview)):
    raise RuntimeError("Expected neither package on the clean emulator")
target(old)
assert "Success" in ui.install(args.old)
assert ui.installed_version() == 18
ui.seed()
ui.launch()
ui.open_notes()
ui.locate(ui.LEGACY, 3)
ui.screenshot("01-old-note-before")
before = ui.shell("run-as", old, "cat", "shared_prefs/learning_os_knowledge_v1.xml")
uid_old = ui.shell("run-as", old, "id", "-u")

target(preview)
assert "Success" in ui.install(args.preview)
assert ui.installed_version() == 19
uid_new = ui.shell("run-as", preview, "id", "-u")
assert uid_old != uid_new, "Unexpected shared Linux UID"
ui.launch()
ui.tap("我的")
ui.tap("关于", 6)
ui.locate("2.1.2-side-by-side", 2)
assert not ui.matches(ui.tree(), "检查更新")
ui.screenshot("02-preview-about")
manifest = ui.shell("dumpsys", "package", preview)
assert "android.permission.REQUEST_INSTALL_PACKAGES" not in manifest
ui.launch()
ui.open_notes()
assert not ui.matches(ui.tree(), ui.LEGACY)
assert ui.LEGACY not in ui.shell("run-as", preview, "cat", "shared_prefs/learning_os_knowledge_v1.xml", check=False)
ui.launch()
ui.tap("我的")
ui.tap("数据管理")
ui.locate("导出全部数据", 3)
ui.screenshot("03-all-data-export")

target(old)
assert ui.installed_version() == 18
assert ui.shell("run-as", old, "cat", "shared_prefs/learning_os_knowledge_v1.xml") == before
ui.launch()
ui.open_notes()
ui.locate(ui.LEGACY, 3)
ui.screenshot("04-old-note-unchanged")
(args.out/"results.json").write_text(json.dumps({
    "bothInstalled": True, "bothLaunched": True, "separateUid": True,
    "originalNotesUnchanged": True, "originalNoteNotShared": True,
    "previewUpdateEntryAndInstallPermissionAbsent": True, "fullExportEntryVisible": True
}, indent=2))
