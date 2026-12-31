"""Проверка опубликованной версии на чистом эмуляторе Android."""
import json
import subprocess
import time
import urllib.request
import xml.etree.ElementTree as ET

BASE = "https://github.com/levkastergit/Tv/releases/latest/download/"
PACKAGE = "ru.russkoetv.plus"


def adb(*args):
    return subprocess.check_output(["adb", *args]).decode().strip()


def screen():
    adb("shell", "uiautomator", "dump", "/sdcard/screen.xml")
    nodes = ET.fromstring(adb("exec-out", "cat", "/sdcard/screen.xml")).iter("node")
    return [n.get("text") for n in nodes if n.get("resource-id") == PACKAGE + ":id/programme"]


with urllib.request.urlopen(BASE + "version.json", timeout=30) as response:
    version = json.load(response)["versionCode"]
urllib.request.urlretrieve(BASE + "tv.apk", "release.apk")
adb("install", "release.apk")
assert f"versionCode={version} " in adb("shell", "dumpsys", "package", PACKAGE)
adb("shell", "am", "start", "-W", "-n", PACKAGE + "/ru.russkoetv.MainActivity")
start = time.monotonic()
while time.monotonic() - start < 160:
    time.sleep(3)
    logs = adb("shell", "logcat", "-d", "-s", "RusskoeTV", "AndroidRuntime")
    if f"на сервере версия {version}, установлена {version}" in logs and "список каналов не получен" not in logs:
        titles = screen()
        if any(" · до " in title for title in titles):
            print("Release", version, "verified in", round(time.monotonic()-start), "seconds", titles)
            break
else:
    print(logs[-3000:])
    print(adb("shell", "dumpsys", "window", "windows").split("mCurrentFocus=")[-1][:200])
    raise AssertionError("Проверка обновлений или загрузка телепрограммы не прошла")
