"""Isolated API 34 visual regression check for the dock and lens preview."""
import importlib.util
from pathlib import Path
import time

spec = importlib.util.spec_from_file_location("flow", Path(__file__).with_name("flow-emulator-compare.py"))
flow = importlib.util.module_from_spec(spec)
spec.loader.exec_module(flow)
flow.PACKAGE = "com.learningos.quiz.glass.optics"
flow.COMPONENT = flow.PACKAGE + "/com.yiqiu.shirohaquiz.DefaultLauncher"
adb = flow.adb
out = Path("flow-emulator-results")

def dump(name):
    time.sleep(1.2)
    flow.screenshot(out / (name + ".png"))
    adb("shell", "uiautomator", "dump", "/sdcard/flow.xml")
    xml = adb("shell", "cat", "/sdcard/flow.xml")
    (out / (name + ".xml")).write_text(xml)
    return xml

def tap(xml, label):
    x, y = flow.find_bounds(xml, label)
    adb("shell", "input", "tap", str(x), str(y))

adb("install", "apps/android/app/build/outputs/apk/native/debug/app-native-debug.apk")
adb("shell","wm","size","1080x2220")
adb("shell","wm","density","395")
adb("install", "baseline/apps/android/app/build/outputs/apk/native/debug/app-native-debug.apk")
candidate = flow.PACKAGE

def profile(package, label):
    flow.PACKAGE = package
    flow.COMPONENT = package + "/com.yiqiu.shirohaquiz.DefaultLauncher"
    flow.launch()
    time.sleep(2)
    xml = dump(label + "-start")
    for tab in ("题库", "统计", "我的", "学习"):
        tap(xml, tab)
        time.sleep(1.1)
    adb("shell", "dumpsys", "gfxinfo", package, "reset")
    for _ in range(2):
        for tab in ("题库", "统计", "我的", "学习"):
            tap(xml, tab)
            time.sleep(1.1)
            if tab == "我的":
                for y, end in ((1580, 680), (540, 1690)):
                    adb("shell","input","swipe","470",str(y),"470",str(end),"480")
                    time.sleep(.8)
    (out / (label + "-frames.txt")).write_text(adb("shell","dumpsys","gfxinfo",package,"framestats"))
    adb("shell", "am", "force-stop", package)

profile("com.learningos.quiz.glass.preview", "baseline")
profile(candidate, "candidate")
adb("logcat", "-c")
try:
    flow.launch()
    time.sleep(2)
    xml = dump("home")
    adb("shell", "dumpsys", "gfxinfo", flow.PACKAGE, "reset")
    for label in ("题库", "统计", "我的"):
        tap(xml, label)
        time.sleep(1.0)
    xml = dump("me")
    adb("shell","input","swipe","470","1560","470","630","460")
    time.sleep(.45)
    flow.screenshot(out / "scroll.png")
    adb("shell","input","swipe","470","500","470","1700","380")
    xml = dump("back")
    tap(xml,"外观偏好")
    xml = dump("standard")
    tap(xml,"极致")
    xml = dump("extreme")
    assert "实时折射 ·" in xml
finally:
    (out / "frames.txt").write_text(adb("shell","dumpsys","gfxinfo",flow.PACKAGE))
    logs = adb("logcat","-d","-s","GlassDock","AndroidRuntime","OpenGLRenderer")
    (out / "runtime.txt").write_text(logs)
assert "Using translucent fallback" not in logs and "FATAL EXCEPTION" not in logs
