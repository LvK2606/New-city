"""Real ADB smoke tests. No external routing endpoint or paired watch required."""
import json
import pathlib
import re
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET

module, apk, directory = sys.argv[1:]
out = pathlib.Path(directory)
out.mkdir(parents=True, exist_ok=True)
pkg = "vn.ridenav.app"
activity = pkg + ("/vn.ridenav.phone.MainActivity" if module == "phone" else "/vn.ridenav.watch.WatchActivity")
results = []

def adb(*args, timeout=45, binary=False, check=True):
    p = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if check and p.returncode:
        raise RuntimeError(f"adb {args}: {p.stderr.decode(errors='replace')}")
    return p.stdout if binary else p.stdout.decode(errors="replace").strip()

def record(name, detail=""):
    results.append({"check": name, "status": "PASS", "detail": detail})
    print("PASS", name, detail, flush=True)

def require(condition, message):
    if not condition:
        raise AssertionError(message)

def hierarchy():
    adb("shell", "uiautomator", "dump", "/sdcard/ridenav-window.xml", timeout=30)
    raw = adb("shell", "cat", "/sdcard/ridenav-window.xml")
    return ET.fromstring(raw), raw

def ui(predicate, label, seconds=45):
    until = time.monotonic() + seconds
    last = ""
    while time.monotonic() < until:
        try:
            tree, last = hierarchy()
            node = next((n for n in tree.iter("node") if n.get("package") == pkg and predicate(n)), None)
            if node is not None:
                return node
        except (RuntimeError, ET.ParseError, subprocess.TimeoutExpired):
            pass
        time.sleep(1)
    (out / "last-window.xml").write_text(last, encoding="utf-8")
    print("UI on failure:", last[:12000], flush=True)
    raise AssertionError("UI not found: " + label)

def label(text):
    return ui(lambda n: n.get("text","").casefold() == text.casefold(), text)

def click(node):
    b = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
    require(len(b) == 4 and b[2] > b[0] and b[3] > b[1], "Invalid UI bounds")
    adb("shell", "input", "tap", str((b[0]+b[2])//2), str((b[1]+b[3])//2))

def capture(name):
    png = adb("exec-out", "screencap", "-p", binary=True)
    require(png[:8] == b"\x89PNG\r\n\x1a\n", "Screenshot invalid")
    (out / (name+".png")).write_bytes(png)
    _, raw = hierarchy()
    (out / (name+".xml")).write_text(raw, encoding="utf-8")

def launch():
    result = adb("shell", "am", "start", "-W", "-n", activity)
    require("Status: ok" in result and "Error" not in result, result)
    record("activity launch", result)

def phone():
    label("RideNav · Dẫn đường")
    label("Tìm đường")
    require(label("Bắt đầu").get("enabled") == "false", "Start enabled without route")
    record("initial navigation controls")
    click(label("Xe máy"))
    for mode in ("Ô tô", "Xe đạp", "Đi bộ"):
        label(mode)
    click(label("Đi bộ"))
    label("Đi bộ")
    record("transport selector interaction")
    capture("phone-mode")
    # Inject a synthetic GPS position; this tests emulator input, not actual routing.
    require("OK" in adb("emu", "geo", "fix", "106.7009", "10.7769"), "GPS console rejected fix")
    record("GPS injection command", "synthetic HCMC fixture, not user location")
    # Settings dialog verifies navigation to a secondary UI and back.
    click(label("Cài đặt · Đồng hồ · Google Maps"))
    label("Quyền đọc thông báo")
    capture("phone-settings")
    click(label("Hủy"))
    label("RideNav · Dẫn đường")
    record("settings open and close")
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    launch()
    label("RideNav · Dẫn đường")
    record("background / reopen smoke", "not foreground-service navigation endurance")
    capture("phone-home")

def watch():
    feature = adb("shell", "pm", "list", "features")
    require("android.hardware.type.watch" in feature, "Not a Wear OS image")
    record("watch system feature")
    label("Chờ điện thoại")
    require(label("Dừng").get("enabled") == "false", "Stop enabled without active session")
    record("unpaired idle state")
    capture("watch-idle")
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    launch()
    label("Chờ điện thoại")
    record("watch reopen")
    capture("watch-reopen")

try:
    adb("wait-for-device")
    require(adb("shell", "getprop", "sys.boot_completed") == "1", "Emulator has not booted")
    record("boot", adb("shell", "getprop", "ro.build.version.sdk"))
    (out / "device.txt").write_text(adb("shell", "getprop")+"\n"+adb("shell","wm","size")+"\n"+adb("shell","wm","density"), encoding="utf-8")
    if module == "watch":
        adb("shell", "dumpsys", "battery", "unplug")
        adb("shell", "dumpsys", "battery", "set", "level", "85")
    adb("shell", "settings", "put", "system", "screen_off_timeout", "600000")
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
    adb("shell", "wm", "dismiss-keyguard", check=False)
    adb("logcat", "-c")
    require(pathlib.Path(apk).is_file(), "APK missing: "+apk)
    require("Success" in adb("install", "-g", "-r", apk, timeout=120), "APK install failed")
    record("APK install")
    launch()
    if module == "phone":
        phone()
    else:
        watch()
    require(bool(adb("shell", "pidof", pkg, check=False)), "App process missing")
    crash = adb("logcat", "-d", "-b", "crash")
    require(pkg not in crash, "Application crash found")
    record("process alive / crash buffer clean")
except Exception as e:
    results.append({"check": "failure", "status": "FAIL", "detail": str(e)})
    traceback.print_exc()
    raise
finally:
    (out / "results.json").write_text(json.dumps({"module":module,"checks":results},ensure_ascii=False,indent=2), encoding="utf-8")
    for name, args in [("logcat.txt",("logcat","-d","-t","2500")),("crash.txt",("logcat","-d","-b","crash")),("activity.txt",("shell","dumpsys","activity","activities"))]:
        try:
            (out / name).write_text(adb(*args,check=False),encoding="utf-8")
        except Exception:
            pass
    try:
        capture("final")
    except Exception:
        pass
