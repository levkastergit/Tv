"""Проверка обновления на одноразовом эмуляторе в GitHub Actions."""
import hashlib
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path


def adb(*args):
    return subprocess.check_output(["adb", *args])


def shell(*args):
    return adb("shell", *args).decode().strip()


def wait_until(check, timeout=40):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if check():
            return
        time.sleep(1)
    raise AssertionError("Истекло время ожидания: " + check.__name__)


def tap(id):
    shell("uiautomator", "dump", "/sdcard/ui.xml")
    nodes = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml")).iter("node")
    for node in nodes:
        if node.get("resource-id") == id and node.get("enabled") == "true":
            x, y, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
            shell("input", "tap", str((x+x2)//2), str((y+y2)//2))
            return True
    return False


metadata = json.loads(Path("new.json").read_text())
package = metadata["applicationId"]
version = metadata["elements"][0]["versionCode"]
server = Path("server")
(server / "version.json").write_text(json.dumps({"versionCode": version, "apk": "tv.apk"}))
now = int(time.time() * 1000)
(server / "epg.json").write_text(json.dumps({"channels": {"pervy": [[now-60000, now+600000, "Test news"]]}}))
http = subprocess.Popen(["python3", "-m", "http.server", "40101", "--bind", "127.0.0.1", "--directory", "server"])
try:
    adb("reverse", "tcp:40101", "tcp:40101")
    adb("install", "app/build/outputs/apk/debug/app-debug.apk")
    shell("appops", "set", package, "REQUEST_INSTALL_PACKAGES", "allow")
    shell("am", "start", "-W", "-n", package + "/ru.russkoetv.MainActivity")
    wait_until(lambda: "Test news" in shell("run-as", package, "cat", "files/epg.json"))
    print("Guide loaded")
    wait_until(lambda: tap(package + ":id/update"))
    wait_until(lambda: "Открываю установщик" in shell("logcat", "-d", "-s", "RusskoeTV"))
    actual = adb("exec-out", "run-as", package, "cat", "cache/updates/update.apk")
    assert hashlib.sha256(actual).digest() == hashlib.sha256((server / "tv.apk").read_bytes()).digest()
    print("Installer started with the exact APK")
    wait_until(lambda: tap("android:id/button1"))
    wait_until(lambda: f"versionCode={version} " in shell("dumpsys", "package", package))
    print("Android installed version", version)
finally:
    print(shell("logcat", "-d", "-s", "RusskoeTV", "AndroidRuntime")[-2000:])
    print(shell("dumpsys", "window", "windows").split("mCurrentFocus=")[-1][:200])
    http.terminate()
