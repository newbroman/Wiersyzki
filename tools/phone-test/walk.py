#!/usr/bin/env python3
"""On a virtual phone: fills version 1.14.1 with saved items, updates it to the new one, and walks through the new one.
Usage: walk.py old.apk new.apk pictures-folder. Needs adb and one running emulator."""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

OLD, NEW, OUT = sys.argv[1:4]
APP = "uk.newbroman.wierszyki"
bad = []

def adb(*a, raw=False, wait=120):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=wait)
    return r.stdout if raw else (r.stdout + r.stderr).decode(errors="replace")

def nodes():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        x = adb("exec-out", "cat", "/sdcard/ui.xml")
        try: return list(ET.fromstring(x[x.index("<?xml"):]).iter("node"))
        except Exception: time.sleep(1)
    return []

def words(): return [w for n in nodes() for w in (n.get("text"), n.get("content-desc")) if w]
def shot(name): open(f"{OUT}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", raw=True))

def tap(text, tries=3):
    for _ in range(tries):
        for n in nodes():
            if text in (n.get("text"), n.get("content-desc")):
                a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
                adb("shell", "input", "tap", str((a + c) // 2), str((b + d) // 2)); time.sleep(1.5); return True
        adb("shell", "input", "swipe", "500", "1500", "500", "700", "400"); time.sleep(1)
    bad.append(f"no '{text}' to tap"); return False

def expect(what, *texts):
    seen = words()
    for t in texts:
        ok = any(t in s for s in seen)
        print("ok  " if ok else "FAIL", what, "-", t)
        if not ok: bad.append(f"{what}: {t}; seen: {seen[:40]}")

def start():
    try: print("start", re.findall(r"TotalTime: \d+", adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", wait=40)))
    except subprocess.TimeoutExpired:
        shot("hang"); bad.append("the app did not start in 40 s")
        open(f"{OUT}/hang.txt", "w").write(adb("shell", "dumpsys", "activity", "activities")[-8000:] + adb("logcat", "-d", "-t", "1500"))
    time.sleep(6)

print(adb("install", "-r", OLD)); start(); time.sleep(8); shot("0-old")
adb("shell", "input", "keyevent", "HOME"); time.sleep(3); adb("shell", "am", "force-stop", APP)
print(adb("install", "-r", NEW)); adb("logcat", "-c"); start(); shot("1-home")
expect("the first page after the update", "Fünf Minuten heute", "Reime")
tap("Meins"); shot("2-mine")
expect("saved items are kept", "Idzie rak", "Gość w dom, Bóg w dom.", "Bułka z masłem.", "Mój własny wiersz")
tap("Fortschritt"); shot("3-progress"); expect("progress is kept", "75%")
adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
tap("Start"); tap("Reime"); tap("Idzie rak"); tap("Alles anhören"); time.sleep(1); shot("4-listening-a"); time.sleep(1); shot("4-listening-b"); time.sleep(1); shot("4-listening-c")
adb("shell", "input", "keyevent", "BACK"); time.sleep(1); adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
tap("Karten"); shot("4-card"); tap("Antwort zeigen"); shot("4-card-open"); tap("Start")
tap("Mehr"); tap("Einstellungen"); shot("5-settings"); expect("settings", "Deutsch")
tap("Dunkel"); shot("6-dark")
tap("Deutsch"); tap("Cymraeg"); time.sleep(4); shot("7-welsh"); expect("the language changes", "Gosodiadau")
adb("shell", "am", "force-stop", APP); start(); shot("8-again"); expect("the language and items stay", "Hafan")
tap("Fy mhethau"); expect("items stay", "Idzie rak")
adb("shell", "settings", "put", "system", "accelerometer_rotation", "0"); adb("shell", "settings", "put", "system", "user_rotation", "1"); time.sleep(3); shot("9-turned")
adb("shell", "settings", "put", "system", "user_rotation", "0"); time.sleep(4)
for night in ("yes", "no"):
    adb("shell", "cmd", "uimode", "night", night); time.sleep(3)
adb("shell", "input", "keyevent", "HOME"); time.sleep(3)
adb("shell", "pm", "clear", APP); time.sleep(12); start(); shot("10-fresh"); expect("a new learner sees the welcome", "Get started")
tap("Get started"); expect("and goes on to the first page", "Five minutes today")
def first(): tap("Start"); shot("11-lesson"); return [w for w in words() if w.startswith("Listen: ")]
one = first(); tap("Continue"); adb("shell", "am", "force-stop", APP); start(); two = first()
print("lesson lines", one, two)
if not one or not two or one == two: bad.append(f"the next lesson has the same line, or none: {one} {two}")
log = adb("logcat", "-d", "-v", "brief")
open(f"{OUT}/log.txt", "w").write("\n".join(l for l in log.splitlines() if re.search(r"AndroidRuntime|wierszyki|TextToSpeech", l))[-20000:])
if "FATAL EXCEPTION" in log and APP in log[log.index("FATAL EXCEPTION"):][:600]: bad.append("the app crashed, see log.txt")
open(f"{OUT}/result.txt", "w").write("\n".join(bad) or "all well")
print("\n".join(bad) or "all well")
sys.exit(1 if bad else 0)
