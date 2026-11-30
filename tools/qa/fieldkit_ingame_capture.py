"""Capture real FieldKit gameplay screenshots in an isolated graphical Minecraft client.

This is a visual client harness, not the Mineflayer protocol bot. It creates a
fresh single-player world through the normal game UI, exercises FieldKit's
waypoint/compact hotkeys, and saves the actual Minecraft window.
"""
import argparse
import csv
import io
import json
import os
import re
import signal
import struct
import subprocess
import time
from pathlib import Path

FATAL = re.compile(
    r"MixinApplyError|InvalidInjectionException|A critical error occurred|"
    r"Failed to initialize GLFW|Failed to start the game|The game crashed|"
    r"ReportedException|Exception in thread \"Render thread\"",
    re.I,
)

def run(*args, timeout=20, check=False):
    p = subprocess.run(args, capture_output=True, text=True, check=False, timeout=timeout)
    if check and p.returncode:
        raise RuntimeError(f"Command failed ({p.returncode}): {' '.join(args)}\n{p.stderr[-2000:]}")
    return p

def window_id():
    p = run("xdotool", "search", "--onlyvisible", "--name", "Minecraft")
    ids = [x for x in p.stdout.splitlines() if x.isdigit()]
    return ids[-1] if ids else None

def screenshot(wid, path):
    p = run("import", "-silent", "-window", wid, str(path), timeout=30)
    if p.returncode or not path.is_file():
        raise RuntimeError("Could not capture the Minecraft window: " + p.stderr[-1000:])
    data = path.read_bytes()
    if data[:8] != b"\x89PNG\r\n\x1a\n" or len(data) < 5000:
        raise RuntimeError("Invalid or empty screenshot")
    width, height = struct.unpack(">II", data[16:24])
    if width < 640 or height < 360:
        raise RuntimeError(f"Screenshot too small: {width}x{height}")
    return width, height

def ocr(path):
    p = run("tesseract", str(path), "stdout", "-l", "rus+eng", "tsv", timeout=25)
    if p.returncode:
        raise RuntimeError("Tesseract OCR failed: " + p.stderr[-1000:])
    words = []
    for row in csv.DictReader(io.StringIO(p.stdout), delimiter="\t"):
        word = (row.get("text") or "").strip().lower().replace("ё", "е")
        try:
            confidence = float(row.get("conf", "-1"))
            x, y = int(row["left"]), int(row["top"])
            w, h = int(row["width"]), int(row["height"])
        except (ValueError, KeyError):
            continue
        if word and confidence >= 15:
            words.append((word, x, y, w, h))
    return words

def find_phrase(words, phrases):
    tokens = [w[0] for w in words]
    for phrase in phrases:
        wanted = [x.lower().replace("ё", "е") for x in phrase.split()]
        for i in range(max(0, len(tokens) - len(wanted) + 1)):
            if tokens[i:i + len(wanted)] == wanted:
                group = words[i:i + len(wanted)]
                x1 = min(w[1] for w in group)
                y1 = min(w[2] for w in group)
                x2 = max(w[1] + w[3] for w in group)
                y2 = max(w[2] + w[4] for w in group)
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None

def wait_window(deadline, log_path, proc):
    end = time.monotonic() + deadline
    while time.monotonic() < end:
        if proc.poll() is not None:
            raise RuntimeError("Minecraft client exited before opening a window")
        content = log_path.read_text(errors="replace") if log_path.is_file() else ""
        if FATAL.search(content):
            raise RuntimeError("Fatal client startup error: " + FATAL.search(content).group(0))
        wid = window_id()
        if wid:
            geom = run("xdotool", "getwindowgeometry", "--shell", wid).stdout
            values = dict(re.findall(r"^(X|Y|WIDTH|HEIGHT)=(\d+)$", geom, re.M))
            if int(values.get("WIDTH", "0")) >= 640 and int(values.get("HEIGHT", "0")) >= 360:
                run("xdotool", "windowmove", wid, "0", "0")
                run("xdotool", "windowsize", wid, "1280", "720")
                run("xdotool", "windowfocus", "--sync", wid)
                return wid
        time.sleep(2)
    raise TimeoutError("No visible Minecraft client window appeared")

def click_label(wid, temp, phrases, timeout=150):
    end = time.monotonic() + timeout
    last_text = ""
    while time.monotonic() < end:
        screenshot(wid, temp)
        words = ocr(temp)
        last_text = " ".join(w[0] for w in words)
        point = find_phrase(words, phrases)
        if point:
            geom = run("xdotool", "getwindowgeometry", "--shell", wid).stdout
            values = dict(re.findall(r"^(X|Y)=(\d+)$", geom, re.M))
            sx = int(values.get("X", "0")) + point[0]
            sy = int(values.get("Y", "0")) + point[1]
            run("xdotool", "mousemove", str(sx), str(sy))
            run("xdotool", "click", "1")
            time.sleep(3)
            return
        time.sleep(2)
    raise TimeoutError(f"Could not find menu button {phrases}; OCR saw: {last_text[:500]}")

def wait_hud(wid, temp, timeout=150):
    end = time.monotonic() + timeout
    last_text = ""
    while time.monotonic() < end:
        screenshot(wid, temp)
        words = ocr(temp)
        last_text = " ".join(w[0] for w in words)
        if "xyz" in last_text:
            return last_text
        time.sleep(3)
    raise TimeoutError("FieldKit HUD did not appear in-game; OCR saw: " + last_text[:500])

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("project")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    project = Path(args.project).resolve()
    if "fieldkit" not in project.name.lower():
        raise SystemExit("This capture harness is scoped to a FieldKit Gradle project.")
    if not os.getenv("DISPLAY"):
        raise SystemExit("Run through xvfb-run.")
    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    run_dir = project / "run"
    run_dir.mkdir(parents=True, exist_ok=True)
    options = run_dir / "options.txt"
    settings = {
        "lang": "ru_ru",
        "guiScale": "2",
        "fullscreen": "false",
        "pauseOnLostFocus": "false",
        "screenWidth": "1280",
        "screenHeight": "720",
    }
    existing = {}
    if options.is_file():
        for line in options.read_text(errors="replace").splitlines():
            if ":" in line:
                key, value = line.split(":", 1)
                existing[key] = value
    existing.update(settings)
    options.write_text("".join(f"{k}:{v}\n" for k, v in existing.items()))

    log_path = out / "client.log"
    temp = out / "menu-probe.png"
    report = {
        "project": str(project),
        "mode": "real-singleplayer-gameplay-capture",
        "status": "failed",
        "manual_client_verified": False,
        "screenshots": [],
    }
    proc = None
    try:
        env = dict(os.environ, LIBGL_ALWAYS_SOFTWARE="1", ALSOFT_DRIVERS="null")
        with log_path.open("w") as log:
            proc = subprocess.Popen(
                ["gradle", "--no-daemon", "runClient"],
                cwd=project, env=env, stdout=log, stderr=subprocess.STDOUT,
                start_new_session=True,
            )
            wid = wait_window(360, log_path, proc)
            report["window"] = run("xdotool", "getwindowname", wid).stdout.strip()
            report["window_id"] = wid

            # Navigate the real Minecraft menus, not a mock screen.
            click_label(wid, temp, ["одиночная игра", "singleplayer"])
            click_label(wid, temp, ["создать новый мир", "create new world"])
            click_label(wid, temp, ["создать новый мир", "create new world"])

            hud_text = wait_hud(wid, temp, timeout=180)
            report["hud_ocr"] = hud_text[:1000]

            # Lock the mouse, mark the current block/player position, then walk.
            run("xdotool", "mousemove", "640", "360")
            run("xdotool", "click", "1")
            time.sleep(1)
            run("xdotool", "key", "b")
            time.sleep(0.5)
            run("xdotool", "keydown", "w")
            time.sleep(1.4)
            run("xdotool", "keyup", "w")
            time.sleep(1)
            full = out / "01-fieldkit-waypoint-full.png"
            dims = screenshot(wid, full)
            report["screenshots"].append({"file": full.name, "size": list(dims), "view": "Full HUD with waypoint"})

            run("xdotool", "key", "v")
            time.sleep(1)
            compact = out / "02-fieldkit-compact.png"
            dims = screenshot(wid, compact)
            report["screenshots"].append({"file": compact.name, "size": list(dims), "view": "Compact HUD"})

            run("xdotool", "key", "v")
            time.sleep(0.5)
            run("xdotool", "key", "h")
            time.sleep(0.5)
            run("xdotool", "key", "h")
            time.sleep(1)
            full2 = out / "03-fieldkit-full-restored.png"
            dims = screenshot(wid, full2)
            report["screenshots"].append({"file": full2.name, "size": list(dims), "view": "Full HUD restored"})

            report.update(status="gameplay-window-captured", manual_client_verified=False)
            return 0
    except Exception as exc:
        report["error"] = str(exc)
        print("FIELDKIT IN-GAME CAPTURE FAILED:", exc)
        return 1
    finally:
        if proc is not None and proc.poll() is None:
            os.killpg(proc.pid, signal.SIGTERM)
            try:
                proc.wait(timeout=20)
            except subprocess.TimeoutExpired:
                os.killpg(proc.pid, signal.SIGKILL)
                proc.wait()
        if temp.is_file():
            report["last_menu_probe"] = temp.name
        report["log_tail"] = log_path.read_text(errors="replace")[-8000:] if log_path.is_file() else ""
        (out / "capture-report.json").write_text(json.dumps(report, indent=2, ensure_ascii=False))
        print(json.dumps({k: v for k, v in report.items() if k != "log_tail"}, indent=2, ensure_ascii=False))

if __name__ == "__main__":
    raise SystemExit(main())
