"""Real OS upgrade + ACTION_SEND + Compose UI smoke, only on CI-created API 34 AVDs.
The reference V2.1 download and a same-key V2.1 rebuild are distinct experiments.
No phone support, no pm clear, uninstall or private learning data.
"""

import argparse
import json
from pathlib import Path
import re
import shlex
import subprocess
import time
import traceback
import xml.etree.ElementTree as ET

PKG = "com.learningos.quiz.debug.features.motion"
MAIN = f"{PKG}/com.yiqiu.shirohaquiz.DefaultLauncher"
LEGACY = "FlowLegacy17"
TITLE = "FlowCheck21"
PAYLOAD = r"""# FlowCheck21

**极限** 与 *导数*：$f(x)=x^2$

$$\lim_{x\to 0}\frac{\sin x}{x}=1$$

| x | f(x) |
| --- | --- |
| 2 | 4 |

~~~python
def f(x):
    return x * x
~~~

> Verify the answer offline.
""".replace("~~~", chr(96) * 3)


def adb(*args, timeout=45, stdin=None, binary=False, check=True):
    result = subprocess.run(["adb", "-s", serial, *args], input=stdin, capture_output=True,
                            timeout=timeout, check=False)
    if binary:
        result.check_returncode()
        return result.stdout
    text = (result.stdout + result.stderr).decode(errors="replace").strip()
    if check and result.returncode:
        raise RuntimeError(f"adb {args[0]} exited {result.returncode}: {text[-600:]}")
    return text


def shell(*args, **kwargs):
    return adb("shell", shlex.join(args), **kwargs)


def screenshot(name):
    time.sleep(.65)
    png = adb("exec-out", "screencap", "-p", binary=True)
    if not png.startswith(b"\x89PNG\r\n\x1a\n"):
        raise RuntimeError("Missing screenshot")
    (out / f"{name}.png").write_bytes(png)


def tree():
    for _ in range(3):
        dump = shell("uiautomator", "dump", "/sdcard/knowledge.xml", timeout=25, check=False)
        if "dumped to" in dump.lower():
            doc = shell("cat", "/sdcard/knowledge.xml")
            (out / "latest.xml").write_text(doc)
            nodes = list(ET.fromstring(doc).iter("node"))
            if any(n.get("package") == PKG for n in nodes):
                return nodes
        time.sleep(.45)
    raise RuntimeError(f"Missing app accessibility tree: {dump}")


def rect(node):
    x, y, r, b = map(int, re.findall(r"-?\d+", node.get("bounds")))
    return x, y, r, b


def labels(node):
    return [node.get(key, "") for key in ("text", "content-desc")]


def matches(nodes, label):
    def score(n):
        values = labels(n)
        if label in values:
            return 2
        return 1 if any(label in v for v in values) else 0
    found = [n for n in nodes if n.get("package") == PKG and score(n)
             and rect(n)[2] > rect(n)[0] and rect(n)[3] > rect(n)[1]]
    return sorted(found, key=lambda n: (-score(n), rect(n)[1]))


def locate(text, scroll=0):
    for i in range(2 + scroll):
        nodes = tree()
        found = matches(nodes, text)
        if found:
            return found[0]
        if i == 0:
            time.sleep(.6)
        elif i <= scroll:
            swipe()
    raise RuntimeError(f"Missing visible label {text}")


def swipe():
    shell("input", "swipe", str(w // 2), str(h * 72 // 100), str(w // 2), str(h * 28 // 100), "540")
    time.sleep(.5)


def hit(node):
    x, y, r, b = rect(node)
    shell("input", "tap", str((x+r)//2), str((y+b)//2))
    time.sleep(.65)


def tap(text, scroll=0):
    hit(locate(text, scroll))


def start(*args):
    result = shell("am", "start", "-W", *args)
    if "Status: ok" not in result or "Error:" in result:
        raise RuntimeError(result)
    time.sleep(1.5)
    return result


def launch():
    shell("am", "force-stop", PKG)
    start("-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", MAIN)


def install(path, upgrade=False):
    result = adb("install", *(["-r"] if upgrade else []), str(path.resolve()), timeout=90, check=False)
    (out / ("upgrade.txt" if upgrade else "install.txt")).write_text(result)
    return result


def installed_version():
    return int(re.search(r"\bversionCode=(\d+)", shell("dumpsys", "package", PKG)).group(1))


def write_fixture(name, values):
    payload = ET.Element("map")
    for key, value in values.items():
        ET.SubElement(payload, "string", name=key).text = value
    cmd = shlex.join(["run-as", PKG, "sh", "-c",
                      f"mkdir -p shared_prefs && test ! -e {name} && cat > {name}"])
    adb("shell", "-T", cmd, stdin=ET.tostring(payload, encoding="utf-8", xml_declaration=True))


def seed():
    # Only just-installed debug V2.1 on an empty API 34 AVD. Never read or edit a real device.
    write_fixture("shared_prefs/learning_os_knowledge_v1.xml", {"points": json.dumps({"schema": 1, "points": [
        {"subject": "Math", "chapter": "Limits", "title": LEGACY, "note": "Synthetic migration example",
         "source": {"bankId": "test-flow", "questionId": "flow-q1", "bankName": "FlowUIBank",
                    "group": "", "number": "1", "stemPreview": "Flow UI practice fixture"}}
    ]})})
    write_fixture("shared_prefs/shiroha_quiz_native.xml", {
        "active_bank_id": "test-flow",
        "banks": json.dumps([{"id": "test-flow", "name": "FlowUIBank", "groupName": "",
                              "questions": [{"id": "flow-q1", "number": "1", "type": "single",
                                             "question": "Flow UI practice fixture", "category": "Limits",
                                             "subject": "Math", "options": [{"key": "A", "text": "Alpha"},
                                                                                 {"key": "B", "text": "Beta"}],
                                             "answer": ["A"], "analysis": "A synthetic answer."}]}])
    })


def open_notes():
    tap("我的")
    tap("知识点")


def migrate():
    seed()
    launch()
    open_notes()
    locate(LEGACY, 2)
    screenshot("01-old-fixture")
    shell("am", "force-stop", PKG)
    upgrade = install(args.candidate, True)
    if "Success" not in upgrade or installed_version() != 18:
        raise RuntimeError(upgrade)
    launch()
    open_notes()
    locate(LEGACY, 3)
    screenshot("02-migrated-note")
    return "Rebuilt V2.1 → V2.1.1 same temporary signer; V1 fixture visible after install -r."


def distributed():
    launch()
    screenshot("01-original")
    upgrade = install(args.candidate, True)
    if "INSTALL_FAILED_UPDATE_INCOMPATIBLE" not in upgrade or installed_version() != 17:
        raise RuntimeError(f"Unexpected upgrade result: {upgrade}")
    launch()
    locate("我的")
    screenshot("02-old-still-runs")
    return "Confirmed BLOCKED: original V2.1 APK → simulator candidate, different cert; code 17 still runs."


def verify_saved_notes():
    # Only read the synthetic notebook we created on the disposable AVD, never preferences from a device.
    raw = shell("run-as", PKG, "cat", "shared_prefs/learning_os_knowledge_v1.xml")
    rows = json.loads(ET.fromstring(raw).findtext("string[@name='points']"))["points"]
    old = [r for r in rows if r["title"] == LEGACY]
    added = [r for r in rows if r["title"] == TITLE]
    if len(old) != 1 or old[0]["note"] != "Synthetic migration example":
        raise RuntimeError("Legacy note missing, changed or duplicated after editor write")
    if len(added) != 1 or added[0]["note"].strip() != PAYLOAD.strip():
        raise RuntimeError("Shared text was not retained verbatim or was saved twice")
    if not all(r.get("id") for r in rows) or len({r["id"] for r in rows}) != len(rows):
        raise RuntimeError("Note IDs missing or duplicated after migration")
    return "Legacy note and entire Markdown/LaTeX source intact on disk, unique IDs."


def send_note():
    launch()
    result = start("-a", "android.intent.action.SEND", "-t", "text/plain", "-p", PKG,
                   "--es", "android.intent.extra.TEXT", PAYLOAD)
    (out / "send-result.txt").write_text(result)
    locate(TITLE)
    screenshot("03-share-edit")
    tap("预览")
    time.sleep(2)
    locate("编辑")
    screenshot("04-preview")
    tap("保存知识点")
    time.sleep(1.5)
    screenshot("05-after-save")
    launch()
    open_notes()
    title = locate(TITLE, 3)
    screenshot("06-after-restart")
    top = rect(title)[1]
    actions = [n for n in matches(tree(), "查看笔记") if rect(n)[1] >= top]
    if actions:
        hit(actions[0])
    else:
        tap("查看笔记", 2)
    time.sleep(1.5)
    locate(TITLE, 1)
    screenshot("07-offline-detail")
    return "Package-restricted ACTION_SEND → editor → preview → save → process restart → note title/detail. Not a test of the OS chooser."


def clipboard():
    # Copy only the app's own synthetic prompt. Do not use a desktop bridge or any external AI provider.
    launch()
    open_notes()
    tap("AI 建议导入", 1)
    tap("复制 AI 提示词")
    time.sleep(4.5)  # Allow the OS clipboard confirmation to disappear.
    tap("返回")
    tap("导入 AI 笔记")
    label = "根据我提供的当天刷题统计"
    if matches(tree(), label):
        raise RuntimeError("Clipboard content appeared before a tap")
    tap("从剪贴板粘贴")
    locate(label)
    screenshot("19-clipboard-paste")
    tap("预览")
    locate(label)
    screenshot("20-clipboard-preview")
    tap("取消")
    locate("导入 AI 笔记", 1)
    return "Copied app-provided synthetic prompt; empty editor until explicit paste, previewed then cancelled."


def check_removed(removed, max_scroll):
    previous = None
    for i in range(max_scroll+1):
        nodes = tree()
        flat = [label for n in nodes for label in labels(n) if label]
        for text in removed:
            if any(text in item for item in flat):
                raise RuntimeError(f"Removed setting still visible: {text}")
        state = [(labels(node), rect(node)) for node in nodes if any(labels(node))]
        if state == previous or i == max_scroll:
            return i + 1
        previous = state
        swipe()


def appearance():
    launch()
    tap("我的")
    tap("外观偏好")
    locate("墨水屏模式")
    screenshot("08-appearance")
    tap("墨水屏模式")
    screenshot("09-ink-appearance")
    if matches(tree(), "卡片动画"):
        raise RuntimeError("Decorative settings still shown after ink activation")
    launch()
    screenshot("10-ink-home")
    for title, name in [("题库", "11-ink-banks"), ("统计", "12-ink-statistics"), ("我的", "13-ink-me")]:
        tap(title)
        screenshot(name)
    tap("知识点")
    locate(TITLE, 3)
    screenshot("14-ink-knowledge")
    launch()
    tap("我的")
    tap("外观偏好")
    locate("墨水屏模式")
    if matches(tree(), "卡片动画"):
        raise RuntimeError("Ink not retained after restart")
    tap("墨水屏模式")
    screenshot("15-restored-appearance")
    locate("卡片动画", 1)
    return "Ink on → cold relaunch → four tabs + notes → off; appearance controls returned."


def removed():
    launch()
    tap("我的")
    count = check_removed(["标准导入格式"], 3)
    for text, deleted, filename in [("外观偏好", ["手机批注入口", "紧凑选项模式"], "16-normal-appearance"),
                                    ("刷题偏好", ["读屏辅助优化"], "17-practice-settings")]:
        launch()
        tap("我的")
        tap(text)
        screenshot(filename)
        count += check_removed(deleted, 9)
    launch()
    tap("题库")
    tap("导入题库", 2)
    screenshot("18-import")
    count += check_removed(["标准导入格式"], 4)
    return f"No removed labels found in {count} sampled UI trees, not a complete accessibility audit."


def compact_practice_notes():
    launch()
    tap("题库")
    tap("FlowUIBank", 2)
    tap("新开练习", 2)
    tap("已记录知识点", 3)
    items = tree()
    for absent in ("关联已有笔记", "只看收藏", "搜索标题", "笔记备份与恢复", "导入 AI 笔记", TITLE):
        if matches(items, absent):
            raise RuntimeError(f"Unrelated knowledge tool or note shown in practice: {absent}")
    locate(LEGACY)
    screenshot("19-compact-practice-notes")
    buttons = matches(items, "查看笔记")
    if buttons:
        hit(buttons[0])
    else:
        tap(LEGACY)
    tap("编辑")
    nodes = tree()
    for absent in ("标题（留空自动提取）", "来源（选填）", "标签（逗号分隔）"):
        if matches(nodes, absent):
            raise RuntimeError(f"Optional metadata was initially expanded: {absent}")
    locate("我的理解")
    locate("更多信息", 2)
    screenshot("20-compact-note-editor")
    tap("取消")
    tap("返回")
    tap("添加知识点")
    locate("我的理解")
    locate("更多信息", 2)
    screenshot("21-compact-add-note")
    tap("取消")
    tap("关闭")
    locate("Flow UI practice fixture", 2)
    return "Existing note is editable, new editor opens with collapsed metadata, and closing notes restores the same question."


def run(case):
    try:
        results[case.__name__] = {"passed": True, "detail": case()}
    except Exception:
        results[case.__name__] = {"passed": False, "detail": traceback.format_exc()}
        try:
            screenshot(f"{case.__name__}-failed")
            if (out / "latest.xml").exists():
                (out / f"{case.__name__}-failed.xml").write_bytes((out / "latest.xml").read_bytes())
        except Exception:
            pass
    finally:
        (out / "results.json").write_text(json.dumps(results, ensure_ascii=False, indent=2))
        print(case.__name__, results[case.__name__], flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--case", choices=["migration", "distributed"], required=True)
    for flag in ("--baseline", "--candidate", "--out"):
        parser.add_argument(flag, type=Path, required=True)
    args = parser.parse_args()
    serial = "emulator-5560" if args.case == "migration" else "emulator-5562"
    out = args.out
    out.mkdir()
    if (shell("getprop", "ro.kernel.qemu") != "1" or shell("getprop", "ro.build.version.sdk") != "34"
            or shell("pm", "path", PKG, check=False).startswith("package:")):
        raise RuntimeError("Requires a clean, isolated API 34 emulator")
    w, h = map(int, re.findall(r"(\d+)x(\d+)", shell("wm", "size"))[-1])
    if "Success" not in install(args.baseline) or installed_version() != 17:
        raise RuntimeError("Could not install V2.1 fixture")
    results = {}
    if args.case == "distributed":
        run(distributed)
    else:
        run(migrate)
        if installed_version() == 17:
            install(args.candidate, True)  # Preserve state, collect independent evidence even if pre-check failed.
        if installed_version() == 18:
            for case in (send_note, verify_saved_notes, appearance, removed, clipboard, compact_practice_notes):
                run(case)
    (out / "crash.txt").write_text(adb("logcat", "-b", "crash", "-d", "-t", "120", check=False))
    if any(not v["passed"] for v in results.values()):
        raise SystemExit(1)
