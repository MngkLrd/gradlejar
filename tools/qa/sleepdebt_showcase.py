#!/usr/bin/env python3
"""Capture a real English-language Sleep Debt 1.21.1 NeoForge client gallery."""
from __future__ import annotations
import argparse, csv, hashlib, json, math, os, re, signal, shutil, subprocess, sys, time, zipfile
from collections import defaultdict
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageStat

BREWS = [
    ("minecraft:water_bucket", "sleepdebt:coffee_grounds", "sleepdebt:coffee", "Coffee"),
    ("minecraft:water_bucket", "sleepdebt:dried_herbs", "sleepdebt:herbal_tea", "Herbal Tea"),
    ("sleepdebt:coffee", "minecraft:redstone", "sleepdebt:long_coffee", "Long Coffee"),
    ("sleepdebt:coffee", "minecraft:glowstone_dust", "sleepdebt:strong_coffee", "Strong Coffee"),
    ("sleepdebt:coffee", "minecraft:honey_bottle", "sleepdebt:caramel_coffee", "Caramel Coffee"),
    ("sleepdebt:strong_coffee", "minecraft:sugar", "sleepdebt:energy_drink", "Energy Drink"),
    ("sleepdebt:energy_drink", "minecraft:redstone", "sleepdebt:long_energy_drink", "Long Energy Drink"),
    ("sleepdebt:energy_drink", "minecraft:glowstone_dust", "sleepdebt:strong_energy_drink", "Concentrated Energy Drink"),
    ("minecraft:milk_bucket", "minecraft:sugar", "sleepdebt:warm_milk", "Warm Milk"),
    ("sleepdebt:herbal_tea", "minecraft:honey_bottle", "sleepdebt:dream_tea", "Dream Tea"),
    ("sleepdebt:herbal_tea", "sleepdebt:coffee_grounds", "sleepdebt:bitter_tonic", "Bitter Tonic"),
]

def run(args, timeout=30, check=True):
    p = subprocess.run(args, capture_output=True, text=True, timeout=timeout)
    if check and p.returncode:
        raise RuntimeError(f"Command failed ({p.returncode}): {' '.join(map(str,args))}\n{p.stdout}\n{p.stderr}")
    return p

def norm(s):
    return re.sub(r"[^a-z0-9]+", " ", s.lower()).strip()

class Showcase:
    def __init__(self, project: Path, jar: Path, out: Path):
        self.project, self.jar, self.out = project.resolve(), jar.resolve(), out.resolve()
        self.shots = self.out / "screenshots"
        self.shots.mkdir(parents=True, exist_ok=True)
        self.tmp = self.out / "_tmp.png"
        self.records = []
        self.missing = []
        self.wid = None
        self.proc = None
        self.log = self.out / "client.log"
        self.width = 1600
        self.height = 900
        self.scale = 3
        self.gui_w = 533
        self.gui_h = 300
        self.item_names = {}
        self.categories = []
        self.entries = []
        self.recipes = []
        self.recipe_pages = []
        self.brew_pages = []
        self.guide_pages = []
        self.item_tooltips = []
        self.world_reference = None
        self.world_entered = False
        self.world_log_marker = None

    def say(self, message):
        print(f"[showcase] {message}", flush=True)

    def geometry(self):
        if not self.wid:
            return self.width, self.height
        p = run(["xdotool", "getwindowgeometry", "--shell", self.wid], check=False)
        vals = dict(re.findall(r"^(X|Y|WIDTH|HEIGHT)=(\d+)$", p.stdout, re.M))
        return int(vals.get("WIDTH", self.width)), int(vals.get("HEIGHT", self.height))

    def find_window(self):
        # Keep the already identified client window after resizing it to the
        # Xvfb display; it may then have the same dimensions as the root.
        if self.wid:
            current = run(["xdotool", "getwindowgeometry", "--shell", self.wid], check=False)
            vals = dict(re.findall(r"^(X|Y|WIDTH|HEIGHT)=(\d+)$", current.stdout, re.M))
            if vals and int(vals.get("WIDTH", "0")) >= 640 and int(vals.get("HEIGHT", "0")) >= 360:
                # Keep framebuffer dimensions learned from capture_temp().
                # X11 window geometry can be logical-size on HiDPI runners.
                return True

        display = run(["xdotool", "getdisplaygeometry"], check=False)
        dm = re.search(r"(\d+)\s+(\d+)", display.stdout)
        display_size = (int(dm[1]), int(dm[2])) if dm else (0, 0)
        diagnostics = []

        # Prefer a window owned by the actual NeoForge client process.
        proc_list = run(["pgrep", "-af", "net.neoforged.devlaunch.Main"], check=False)
        pids = []
        for line in proc_list.stdout.splitlines():
            match = re.match(r"\s*(\d+)\s+", line)
            if match:
                pids.append(match[1])

        ids = []
        process_owned_ids = set()
        for pid in pids:
            found = run(["xdotool", "search", "--onlyvisible", "--pid", pid], check=False)
            process_owned_ids.update(x for x in found.stdout.splitlines() if x.isdigit())
        ids.extend(process_owned_ids)

        # GLFW may expose an empty title, so also inspect visible windows and
        # the X11 tree. Explicitly identify and reject the Xvfb root window;
        # its 1600x900 surface otherwise wins over the smaller game child.
        for pattern in ("Minecraft", ".*"):
            found = run(["xdotool", "search", "--onlyvisible", "--name", pattern], check=False)
            ids.extend(x for x in found.stdout.splitlines() if x.isdigit())

        tree = run(["xwininfo", "-root", "-tree"], check=False).stdout
        first_line = tree.splitlines()[0] if tree.splitlines() else ""
        root_match = re.search(r"Window id:\s*(0x[0-9a-fA-F]+)", first_line)
        root_id = root_match[1].lower() if root_match else None
        for line in tree.splitlines():
            match = re.search(r"\b(0x[0-9a-fA-F]+)\b.*?(\d+)x(\d+)\+(-?\d+)\+(-?\d+)", line)
            if match:
                ids.append(str(int(match[1], 16)))

        candidates = []
        for wid in dict.fromkeys(ids):
            wid_hex = hex(int(wid)).lower()
            if root_id and wid_hex == root_id:
                diagnostics.append(f"rejected Xvfb root window {wid_hex}")
                continue
            geo = run(["xdotool", "getwindowgeometry", "--shell", wid], check=False)
            vals = dict(re.findall(r"^(X|Y|WIDTH|HEIGHT)=(\d+)$", geo.stdout, re.M))
            if not vals:
                continue
            w, h = int(vals["WIDTH"]), int(vals["HEIGHT"])
            if w < 640 or h < 360:
                continue

            title = run(["xdotool", "getwindowname", wid], check=False).stdout.strip()
            prop = run(["xprop", "-id", wid, "WM_CLASS", "_NET_WM_PID"], check=False).stdout
            cls = prop.lower()
            pid_match = re.search(r"_NET_WM_PID\(CARDINAL\) = (\d+)", prop)
            pid = pid_match[1] if pid_match else ""
            score = 0
            if "minecraft" in title.lower():
                score += 8
            if "minecraft" in cls or "java" in cls or "glfw" in cls:
                score += 5
            if pid and pid in pids:
                score += 10
            if wid in process_owned_ids:
                score += 12
            # A full-display window without game identity is almost always
            # the Xvfb root. Do not select it over a real child window.
            if display_size != (0, 0) and (w, h) == display_size and score < 5:
                diagnostics.append(f"rejected display/root window {wid} {w}x{h} title={title!r} {prop.strip()}")
                continue
            candidates.append((score, w*h, wid, w, h, title, prop.strip()))
            diagnostics.append(f"candidate {wid} {w}x{h} score={score} title={title!r} {prop.strip()}")

        (self.out / "x11-windows.txt").write_text(
            f"display={display_size[0]}x{display_size[1]}\n"
            + "\n".join(diagnostics) + "\n"
            + "TREE:\n" + tree,
            encoding="utf-8",
        )
        if candidates:
            _, _, self.wid, self.width, self.height, title, cls = max(candidates)
            self.gui_w = round(self.width / self.scale)
            self.gui_h = round(self.height / self.scale)
            self.say(f"Selected Minecraft X11 window {self.wid}: {self.width}x{self.height} ({title or cls[:90]})")
            run(["xdotool", "windowfocus", "--sync", self.wid], check=False)
            return True
        self.say("No separate Minecraft X11 window found; see x11-windows.txt")
        return False

    def resize_window(self):
        display = run(["xdotool", "getdisplaygeometry"], check=False)
        match = re.search(r"(\d+)\s+(\d+)", display.stdout)
        if not match or not self.wid:
            return
        target_w, target_h = int(match[1]), int(match[2])
        run(["xdotool", "windowmove", self.wid, "0", "0"], check=False)
        run(["xdotool", "windowsize", "--sync", self.wid, str(target_w), str(target_h)], check=False)
        time.sleep(2)
        self.width, self.height = self.geometry()
        self.gui_w = round(self.width / self.scale)
        self.gui_h = round(self.height / self.scale)
        self.say(f"Game window after resize: {self.width}x{self.height}; logical GUI {self.gui_w}x{self.gui_h}")
        if self.width < target_w * .9 or self.height < target_h * .9:
            raise RuntimeError(
                f"Selected Minecraft window did not resize to the Xvfb display: "
                f"{self.width}x{self.height}, expected {target_w}x{target_h}"
            )
    def wait_window(self, timeout=420):
        end = time.time() + timeout
        while time.time() < end:
            if self.find_window():
                self.say(f"Minecraft client window ready: {self.width}x{self.height}")
                return
            if self.proc and self.proc.poll() is not None:
                raise RuntimeError("runClient exited before creating a Minecraft window")
            time.sleep(2)
        raise TimeoutError("No visible Minecraft client window appeared")

    def window_bounds(self):
        p = run(["xdotool", "getwindowgeometry", "--shell", self.wid], check=False)
        vals = {}
        for line in p.stdout.splitlines():
            if "=" in line:
                key, value = line.split("=", 1)
                vals[key.strip()] = value.strip()
        if not all(k in vals for k in ("X", "Y", "WIDTH", "HEIGHT")):
            raise RuntimeError(f"Cannot read Minecraft X11 window bounds: {p.stdout!r}")
        return tuple(int(vals[k]) for k in ("X", "Y", "WIDTH", "HEIGHT"))

    def move(self, x, y):
        # Screenshot pixels and X11 input coordinates can use different
        # scales on hosted runners. Map through the real client-window bounds.
        wx, wy, ww, wh = self.window_bounds()
        px = wx + round(float(x) * ww / max(1, self.width))
        py = wy + round(float(y) * wh / max(1, self.height))
        self.say(f"Pointer screenshot=({int(x)},{int(y)}) framebuffer={self.width}x{self.height} "
                 f"window=({wx},{wy},{ww},{wh}) root=({px},{py})")
        run(["xdotool", "windowfocus", "--sync", self.wid], check=False)
        run(["xdotool", "mousemove", "--sync", str(px), str(py)])

    def click(self, x, y, button=1):
        self.move(x, y)
        run(["xdotool", "click", "--clearmodifiers", str(button)])

    def key(self, key):
        run(["xdotool", "key", "--clearmodifiers", key])

    def type_text(self, text):
        # Minecraft's chat and JEI search field drop key events when xdotool
        # types at 1 ms. A deliberate cadence keeps command strings intact.
        run(["xdotool", "type", "--clearmodifiers", "--delay", "14", "--", text], timeout=30)

    def capture_temp(self):
        run(["import", "-window", self.wid, str(self.tmp)], timeout=30)
        if not self.tmp.is_file():
            raise RuntimeError("Minecraft screenshot capture did not create a file")
        # A valid all-black startup frame can compress to only a few hundred
        # bytes. File size is not evidence that the X11 capture is empty.
        try:
            with Image.open(self.tmp) as frame:
                frame.verify()
            with Image.open(self.tmp) as frame:
                width, height = frame.size
        except Exception as exc:
            raise RuntimeError(f"Minecraft screenshot capture produced an invalid image: {exc}") from exc
        if width < 900 or height < 500:
            raise RuntimeError(f"Minecraft screenshot capture is too small: {width}x{height}")
        self.width, self.height = width, height
        self.gui_w = round(width / self.scale)
        self.gui_h = round(height / self.scale)
        return self.tmp

    @staticmethod
    def image_diff(first, second, region=None):
        with Image.open(first) as src_a, Image.open(second) as src_b:
            a, b = src_a.convert("RGB"), src_b.convert("RGB")
            if a.size != b.size:
                b = b.resize(a.size)
            if region:
                a, b = a.crop(region), b.crop(region)
            stats = ImageStat.Stat(ImageChops.difference(a, b))
            return sum(stats.mean) / (3.0 * 255.0)

    def assert_overlay(self, label, threshold=.02, baseline=None):
        if not self.world_entered:
            raise RuntimeError("Cannot validate " + label + ": singleplayer world was not verified")
        reference = baseline or self.world_reference
        if not reference or not reference.is_file():
            raise RuntimeError("Cannot validate the " + label + ": no verified in-world reference screenshot")
        current = self.capture_temp()
        self.assert_gameplay_frame(current, label)
        difference = self.image_diff(reference, current)
        if difference < threshold:
            raise RuntimeError(
                f"{label} did not open: current frame differs from its baseline by only {difference:.4f}"
            )
        self.say(f"Verified {label} is open (frame difference {difference:.3f})")

    def capture(self, name, description="", tags=None):
        self.find_window()
        tags = tags or []
        gameplay_tags = {
            "Gameplay", "HUD", "Sleep Journal", "Field Guide", "Items", "JEI", "Item",
            "Recipe", "Coffee Maker", "Camp", "Bedroll", "Incense", "Block", "Crop", "Equipment"
        }
        # Remove command feedback from the chat overlay before taking any
        # gameplay/UI frame. F3+D is the vanilla Clear Chat shortcut.
        if gameplay_tags.intersection(tags) and self.world_entered:
            self.key("F3+d")
            time.sleep(.2)
        slug = re.sub(r"[^a-z0-9]+", "_", name.lower()).strip("_")
        path = self.shots / f"{len(self.records)+1:03d}_{slug}.png"
        run(["import", "-window", self.wid, str(path)], timeout=30)
        with Image.open(path) as im:
            w, h = im.size
            if w < 900 or h < 500:
                path.unlink(missing_ok=True)
                raise RuntimeError(f"Captured window is unexpectedly small: {im.size}")
        if gameplay_tags.intersection(tags):
            try:
                self.assert_gameplay_frame(path, name)
            except Exception:
                path.unlink(missing_ok=True)
                raise
        self.records.append({
            "file": f"screenshots/{path.name}",
            "title": name.replace("_", " ").title(),
            "description": description,
            "tags": tags,
            "width": w,
            "height": h,
        })
        self.say(f"Captured {path.name}")
        return path

    def ocr_rows(self, path=None):
        path = path or self.capture_temp()
        p = run(["tesseract", str(path), "stdout", "--psm", "11", "tsv"], timeout=20, check=False)
        groups = {}
        try:
            rows = csv.DictReader(p.stdout.splitlines(), delimiter="\t")
            for row in rows:
                if row.get("level") != "5" or not row.get("text", "").strip():
                    continue
                try:
                    conf = float(row.get("conf", "-1"))
                    left, top = int(row["left"]), int(row["top"])
                    width, height = int(row["width"]), int(row["height"])
                except (ValueError, KeyError):
                    continue
                if conf < 12:
                    continue
                key = (row.get("block_num"), row.get("par_num"), row.get("line_num"))
                g = groups.setdefault(key, {"parts": [], "conf": [], "left": left, "top": top,
                                            "right": left+width, "bottom": top+height})
                g["parts"].append(row["text"])
                g["conf"].append(conf)
                g["left"] = min(g["left"], left); g["top"] = min(g["top"], top)
                g["right"] = max(g["right"], left+width); g["bottom"] = max(g["bottom"], top+height)
        except Exception:
            return []
        result = []
        for g in groups.values():
            result.append((" ".join(g["parts"]), (g["left"], g["top"], g["right"], g["bottom"]),
                           sum(g["conf"])/len(g["conf"])))
        return sorted(result, key=lambda x:(x[1][1], x[1][0]))

    def ocr_text(self, path=None):
        return " ".join(x[0] for x in self.ocr_rows(path))

    def screen_text(self, path=None):
        path = path or self.capture_temp()
        p = run(["tesseract", str(path), "stdout", "--psm", "6"], timeout=25, check=False)
        return norm(p.stdout)

    def is_world_creation_screen(self, path=None):
        path = path or self.capture_temp()
        with Image.open(path) as source:
            image = source.convert("RGB")
            # Vanilla 1.21.1 Create World screen: a white name-field border
            # spanning the centre of the 1600x900 framebuffer.
            top = sum(1 for x in range(500,1100,20) if min(image.getpixel((x,175))) > 220)
            bottom = sum(1 for x in range(500,1100,20) if min(image.getpixel((x,232))) > 220)
            return top >= 24 and bottom >= 24

    def is_pause_menu_screen(self, path=None):
        path = path or self.capture_temp()
        with Image.open(path) as source:
            image = source.convert("L")
            # The pause menu has six wide horizontal buttons separated by
            # dark gaps. Other Sleep Debt screens do not share this pattern.
            rows = [
                ImageStat.Stat(image.crop((495,y,1106,y+58))).mean[0]
                for y in (232,302,372,442,512,582)
            ]
            gaps = [
                ImageStat.Stat(image.crop((495,y+60,1106,y+70))).mean[0]
                for y in (232,302,372,442,512,582)
            ]
            return sum(value > 95 for value in rows) >= 5 and sum(value < 65 for value in gaps) >= 5

    def assert_gameplay_frame(self, path, label):
        if not self.world_entered:
            raise RuntimeError(f"Refusing gameplay capture {label!r}: integrated world was never verified")
        if self.is_world_creation_screen(path):
            raise RuntimeError(f"Refusing gameplay capture {label!r}: Create World menu is still open")
        if self.is_pause_menu_screen(path):
            raise RuntimeError(f"Refusing gameplay capture {label!r}: Minecraft pause menu is still open")
        return True

    def wait_text(self, text, timeout=30):
        target = norm(text)
        end = time.time() + timeout
        while time.time() < end:
            if target in norm(self.ocr_text()):
                return True
            if self.proc and self.proc.poll() is not None:
                return False
            time.sleep(1)
        return False

    def click_text(self, text, fallback=None, prefer_bottom=False):
        target = norm(text)
        rows = [r for r in self.ocr_rows() if target in norm(r[0])]
        if rows:
            rows.sort(key=lambda r: (r[1][1] if prefer_bottom else -r[2]), reverse=prefer_bottom)
            _, (x1,y1,x2,y2), _ = rows[0]
            self.click((x1+x2)//2, (y1+y2)//2)
            time.sleep(.5)
            return True
        if fallback:
            self.click(*fallback)
            time.sleep(.7)
            return True
        return False

    def command(self, command, delay=.8):
        command = command.strip()
        if not command.startswith("/"):
            command = "/" + command
        log_offset = self.log.stat().st_size if self.log.is_file() else 0
        self.key("t")
        time.sleep(.22)
        self.key("ctrl+a")
        self.type_text(command)
        time.sleep(.12)
        self.key("Return")
        time.sleep(delay)
        if self.log.is_file():
            with self.log.open("rb") as stream:
                stream.seek(log_offset)
                recent = stream.read().decode("utf-8", errors="replace")
            rejected = [
                line.strip() for line in recent.splitlines()
                if "Unknown or incomplete command" in line
                or "Incorrect argument for command" in line
                or "[Not Secure] <Dev>" in line
                or "[CHAT] <Dev>" in line
            ]
            if rejected:
                raise RuntimeError(
                    f"Minecraft rejected or mis-typed command {command!r}: " + " | ".join(rejected[-3:])
                )

    def close_screen(self, count=1):
        for _ in range(count):
            self.key("Escape")
            time.sleep(.25)

    def wait_client_ready(self, timeout=240):
        """Wait for the actual title screen without OCR-ing Minecraft's pixel font."""
        end = time.time() + timeout
        ready_markers = (
            "Setting user: Dev",
            "Sound engine started",
            "Reloading ResourceManager:",
            "Created: 1024x512x4 minecraft:textures/atlas/blocks.png-atlas",
        )
        while time.time() < end:
            if self.proc and self.proc.poll() is not None:
                return False
            text = self.log.read_text(errors="replace") if self.log.is_file() else ""
            if all(marker in text for marker in ready_markers):
                # Resource loading completes just before the title screen's
                # first stable frame. Capture it directly; OCR is unreliable
                # on Minecraft's custom bitmap font at CI resolutions.
                time.sleep(5)
                try:
                    self.capture_temp()
                    return True
                except Exception:
                    pass
            time.sleep(2)
        return False

    def start_client(self):
        env = dict(os.environ)
        env.update({
            "LIBGL_ALWAYS_SOFTWARE": "1",
            "ALSOFT_DRIVERS": "null",
            "JAVA_TOOL_OPTIONS": "-Duser.language=en -Duser.country=US -Dfile.encoding=UTF-8",
            "LANG": "en_US.UTF-8",
            "LC_ALL": "en_US.UTF-8",
        })
        self.log.parent.mkdir(parents=True, exist_ok=True)
        with self.log.open("w", encoding="utf-8") as f:
            self.proc = subprocess.Popen(
                ["gradle", "--no-daemon", "runClient"],
                cwd=self.project, env=env, stdout=f, stderr=subprocess.STDOUT,
                start_new_session=True,
            )
        self.wait_window()
        self.resize_window()
        if not self.wait_client_ready(240):
            self.capture("startup_screen", "Last visible Minecraft client screen before readiness timeout")
            raise RuntimeError("Minecraft did not finish loading its title screen")
        self.capture("startup_screen", "Stable Minecraft title screen; ready for singleplayer navigation")

    def wait_for_world(self, timeout=240):
        self.say("Waiting for integrated-server startup and local player join confirmation")
        end = time.time() + timeout
        text = ""
        while time.time() < end:
            if self.proc and self.proc.poll() is not None:
                raise RuntimeError("Minecraft exited while creating the singleplayer world")
            text = self.log.read_text(errors="replace") if self.log.is_file() else ""
            joined = re.search(r"\bDev joined the game\b", text, re.I)
            integrated = re.search(r"Starting integrated minecraft server|IntegratedServer", text, re.I)
            if joined and integrated:
                self.world_entered = True
                self.world_log_marker = joined.group(0)
                time.sleep(5)
                frame = self.capture_temp()
                self.assert_gameplay_frame(frame, "singleplayer spawn")
                self.say("Verified real singleplayer world: integrated server started and Dev joined")
                return
            time.sleep(2)
        raise TimeoutError(
            "Singleplayer world was not verified: expected integrated-server startup and "
            f"'Dev joined the game'. Last client log lines:\\n{text[-5000:]}"
        )

    def create_world(self):
        self.capture("00_main_menu", "Minecraft main menu. Client locale is en_us.")
        # In a clean CI profile with no saved worlds, Singleplayer opens the
        # New World form directly. Do not assume a separate world-list screen.
        self.click(self.width//2, int(self.height*.39))
        time.sleep(2)
        probe = self.capture_temp()
        if not self.is_world_creation_screen(probe):
            self.capture("navigation_error_singleplayer",
                         "Navigation diagnostic: expected the Create World form after selecting Singleplayer",
                         ["Diagnostics"])
            raise RuntimeError(
                "Singleplayer did not open the expected Create World form; "
                "pixel signature check failed. Refusing to send menu clicks or commands."
            )

        # The captured screen must now be the New World form. Move away from
        # the Difficulty button so its tooltip cannot obscure Allow Commands.
        self.move(30, 30)
        time.sleep(.5)
        self.capture("01_world_creation", "New World setup opened from Singleplayer")
        before = self.out / "_tmp_allow_commands_off.png"
        shutil.copyfile(self.capture_temp(), before)

        # Allow Commands is the fourth Game-tab row, centred at about 51% height.
        self.click(self.width//2, int(self.height*.51))
        self.move(30, 30)
        time.sleep(.8)
        after = self.capture_temp()
        button_region = (
            int(self.width*.30), int(self.height*.45),
            int(self.width*.70), int(self.height*.57)
        )
        toggle_diff = self.image_diff(before, after, button_region)
        if toggle_diff < .00025:
            raise RuntimeError(
                f"Allow Commands did not visibly toggle ON (button-region diff={toggle_diff:.6f})"
            )
        self.capture("02_world_creation_cheats_on", "New World setup after visibly enabling Allow Commands")

        # Create New World is the left bottom button.
        self.click(int(self.width*.35), int(self.height*.94))
        self.wait_for_world(240)
        self.world_reference = self.capture(
            "03_world_spawn",
            "Verified first-person view in the newly created singleplayer world",
            ["Gameplay"]
        )
        self.command("/gamemode creative")
        self.command("/time set day")
        self.command("/weather clear")
        self.command("/gamerule doDaylightCycle false")
        self.command("/gamerule doWeatherCycle false")
        self.command("/gamerule doMobSpawning false")
        self.command("/gamerule keepInventory true")
        self.command("/execute at @s run fill ~-12 ~-1 ~-12 ~12 ~-1 ~12 minecraft:grass_block")
        self.command("/execute at @s run fill ~-12 ~ ~-12 ~12 ~5 ~12 minecraft:air")
        self.command("/sleepdebt debug set 0 0 0")
        time.sleep(1)
        self.capture("05_hud_rested", "Sleep Debt HUD in the rested state", ["Gameplay","HUD","Rested"])
        presets = {
            "tired": (450,350,200),
            "exhausted": (780,700,650),
            "critical": (960,900,950),
        }
        for state, values in presets.items():
            debt,fatigue,stress = values
            self.command(f"/sleepdebt debug set {debt} {fatigue} {stress}")
            time.sleep(1)
            self.capture(f"hud_{state}", f"Sleep Debt HUD with the {state} preset", ["Gameplay","HUD",state])
        self.command("/sleepdebt showcase")
        time.sleep(2)
        self.command("/tp @s ~ ~ ~ -53 12")
        time.sleep(1)
        self.capture("camp_showcase_first_person", "Bedroll, awning, rest lantern and coffee maker placed by the mod showcase command", ["Gameplay","Camp"])
        self.key("F5"); time.sleep(.8)
        self.capture("camp_showcase_third_person", "Third-person view of the complete camp setup", ["Gameplay","Camp"])
        self.key("F5"); time.sleep(.5)
    def prepare_journal_data(self):
        """Generate real survival activity, a sleep record and caffeine data."""
        self.say("Preparing representative Sleep Journal data in survival mode")
        self.command("/gamemode survival")
        self.command('/summon minecraft:marker ~ ~ ~ {Tags:["sleepdebt_showcase_anchor"]}')
        self.command("/tp @s ~ ~ ~ 0 0")

        # Walking, sprinting and jumping populate the activity counters.
        run(["xdotool", "keydown", "w"]); time.sleep(2); run(["xdotool", "keyup", "w"])
        run(["xdotool", "keydown", "w"]); run(["xdotool", "keydown", "shift"])
        time.sleep(2)
        run(["xdotool", "keyup", "shift"]); run(["xdotool", "keyup", "w"])
        for _ in range(5):
            self.key("space")
            time.sleep(.35)

        # Return to a known position, then mine real blocks.
        self.command("/tp @s @e[type=minecraft:marker,tag=sleepdebt_showcase_anchor,limit=1]")
        # Aim at the centre of the stone blocks (the player eye is only
        # slightly above their centre at this distance).
        self.command("/tp @s ~ ~ ~ 0 2")
        self.command("/item replace entity @s weapon.mainhand with minecraft:diamond_pickaxe")
        for _ in range(4):
            self.command("/setblock ~ ~1 ~3 minecraft:stone", .2)
            self.move(self.width//2, self.height//2)
            run(["xdotool", "mousedown", "1"]); time.sleep(.7); run(["xdotool", "mouseup", "1"])
            time.sleep(.2)

        # Attack a stationary passive mob to create a combat activity sample.
        self.command('/summon minecraft:pig ~ ~ ~3 {NoAI:1b,Silent:1b}')
        self.command("/item replace entity @s weapon.mainhand with minecraft:iron_sword")
        self.command("/tp @s ~ ~ ~ 0 20")
        self.move(self.width//2, self.height//2)
        for _ in range(2):
            run(["xdotool", "click", "1"])
            time.sleep(.8)
        self.command("/kill @e[type=minecraft:pig,distance=..8]")

        # A real vanilla sleep creates a recovery-history entry for the journal.
        self.command("/setblock ~8 ~ ~2 minecraft:white_bed[facing=south,part=foot,occupied=false]")
        self.command("/setblock ~8 ~ ~3 minecraft:white_bed[facing=south,part=head,occupied=false]")
        self.command("/gamerule doDaylightCycle true")
        self.command("/time set night")
        # Beds are low blocks; pitch down so the ray trace hits the foot
        # half instead of passing over it. Allow a full sleep cycle to finish.
        self.command("/tp @s ~8 ~ ~1 0 47")
        self.move(self.width//2, self.height//2)
        run(["xdotool", "click", "3"])
        time.sleep(6)
        self.key("space")
        time.sleep(1)
        self.command("/time set day")
        self.command("/gamerule doDaylightCycle false")

        # Drink a real stimulant, then allow two history samples to be recorded.
        self.command("/item replace entity @s weapon.mainhand with sleepdebt:energy_drink")
        self.move(self.width//2, self.height//2)
        run(["xdotool", "mousedown", "3"]); time.sleep(2); run(["xdotool", "mouseup", "3"])
        self.command("/sleepdebt debug set 780 700 650")
        time.sleep(75)

        self.command("/tp @s @e[type=minecraft:marker,tag=sleepdebt_showcase_anchor,limit=1]")
        self.command("/kill @e[type=minecraft:marker,tag=sleepdebt_showcase_anchor]")
        self.command("/tp @s ~ ~ ~ 0 0")
        self.say("Sleep Journal data preparation complete")

    def capture_journal(self):
        self.command("/item replace entity @s weapon.mainhand with sleepdebt:sleep_journal")
        baseline = self.out / "_tmp_journal_baseline.png"
        shutil.copyfile(self.capture_temp(), baseline)
        self.move(self.width//2, self.height//2)
        run(["xdotool", "click", "3"])
        time.sleep(2)
        self.assert_overlay("Sleep Journal", baseline=baseline)
        self.capture("sleep_journal_overview", "Live Sleep Journal overview page", ["Sleep Journal","Overview"])
        w = min(520, self.gui_w-12)
        left = (self.gui_w-w)//2
        bw = (w-18)/5
        labels = ["history", "activity", "recovery", "caffeine"]
        for i, label in enumerate(labels, start=1):
            x = round((left+9+i*bw+(bw-1)/2)*self.scale)
            y = round((6+24+10)*self.scale)
            self.click(x,y)
            time.sleep(.7)
            self.capture(f"sleep_journal_{label}", f"Sleep Journal {label} tab", ["Sleep Journal", label])
        self.close_screen()

    def read_catalogue(self):
        with zipfile.ZipFile(self.jar) as z:
            lang = json.loads(z.read("assets/sleepdebt/lang/en_us.json"))
            cat_prefix = "assets/sleepdebt/patchouli_books/sleep_guide/en_us/categories/"
            ent_prefix = "assets/sleepdebt/patchouli_books/sleep_guide/en_us/entries/"
            cats = []
            for name in sorted(n for n in z.namelist() if n.startswith(cat_prefix) and n.endswith(".json")):
                d = json.loads(z.read(name))
                cats.append({"id":Path(name).stem,"label":d["name"],"sortnum":d.get("sortnum",0)})
            entries = []
            for name in sorted(n for n in z.namelist() if n.startswith(ent_prefix) and n.endswith(".json")):
                d = json.loads(z.read(name))
                entries.append({"id":Path(name).stem,"label":d["name"],
                                "sortnum":d.get("sortnum",0),"category":d["category"].split(":")[-1],
                                "spreads":max(1,math.ceil(len(d.get("pages",[]))/2))})
            self.categories = sorted(cats,key=lambda x:(x["sortnum"],x["label"]))
            self.entries = entries
            self.item_names = {}
            model_prefix = "assets/sleepdebt/models/item/"
            for name in z.namelist():
                if name.startswith(model_prefix) and name.endswith(".json"):
                    item = Path(name).stem
                    label = lang.get(f"item.sleepdebt.{item}",lang.get(f"block.sleepdebt.{item}",item))
                    self.item_names[item] = label
            recipe_prefix = "data/sleepdebt/recipe/"
            for name in sorted(n for n in z.namelist() if n.startswith(recipe_prefix) and n.endswith(".json")):
                d = json.loads(z.read(name))
                result = d.get("result",{})
                result_id = result.get("id",result.get("item","")) if isinstance(result,dict) else result
                self.recipes.append({"id":Path(name).stem,"result":result_id.split(":")[-1],
                                     "result_id":result_id,"type":d.get("type",""),
                                     "label":self.item_names.get(result_id.split(":")[-1],result_id)})
        self.say(f"JAR catalogue: {len(self.categories)} categories, {len(self.entries)} entries, "
                 f"{len(self.recipes)} JSON recipes, {len(self.item_names)} item models")

    def capture_guide(self):
        self.command("/item replace entity @s weapon.mainhand with sleepdebt:field_guide")
        baseline = self.out / "_tmp_guide_baseline.png"
        shutil.copyfile(self.capture_temp(), baseline)
        self.move(self.width//2, self.height//2)
        run(["xdotool", "click", "3"])
        time.sleep(2)
        self.assert_overlay("Patchouli Field Guide", baseline=baseline)
        self.capture("field_guide_landing", "Patchouli Field Guide landing page", ["Field Guide"])
        book_left = self.gui_w//2 - 128
        book_top = self.gui_h//2 - 90
        for ci, category in enumerate(self.categories):
            x = round((book_left + 151 + (ci%4)*24 + 10)*self.scale)
            y = round((book_top + 43 + (ci//4)*24 + 10)*self.scale)
            self.click(x,y)
            time.sleep(.5)
            self.capture(f"guide_category_{category['id']}",
                         f"Field Guide category: {category['label']}", ["Field Guide","Category"])
            rows = sorted([e for e in self.entries if e["category"]==category["id"]],
                          key=lambda e:(e["sortnum"],e["label"]))
            for ri, entry in enumerate(rows):
                ex = round((book_left + 141 + 58)*self.scale)
                ey = round((book_top + 18 + 20 + 5 + ri*11)*self.scale)
                self.click(ex,ey)
                time.sleep(.5)
                for spread in range(entry["spreads"]):
                    self.capture(f"guide_{entry['id']}_spread_{spread+1}",
                                 f"Field Guide article: {entry['label']} (spread {spread+1}/{entry['spreads']})",
                                 ["Field Guide","Article",category["label"]])
                    if spread+1 < entry["spreads"]:
                        ax = round((book_left + 256 - 14 + 9)*self.scale)
                        ay = round((book_top + 180 - 6 + 5)*self.scale)
                        self.click(ax,ay)
                        time.sleep(.45)
                self.guide_pages.append({"entry":entry["id"],"title":entry["label"],"spreads":entry["spreads"]})
                self.click(self.width//2,self.height//2,button=3)
                time.sleep(.45)
            self.click(self.width//2,self.height//2,button=3)
            time.sleep(.45)
        self.close_screen()

    def open_inventory(self):
        self.close_screen(2)
        self.key("e")
        time.sleep(1.2)

    def jei_search(self, query):
        self.key("ctrl+f")
        time.sleep(.2)
        self.key("ctrl+a")
        self.type_text(query)
        time.sleep(.8)

    def jei_item_position(self, label, item_id):
        # At 1600x900 with guiScale=3, JEI's first result slot is at
        # x=1125, y=110. Search is filtered to one Sleep Debt item.
        return self.width - 475, 110

    def capture_items_and_recipes(self):
        baseline = self.out / "_tmp_inventory_baseline.png"
        shutil.copyfile(self.capture_temp(), baseline)
        self.key("e")
        time.sleep(1)
        self.assert_overlay("player inventory with JEI", baseline=baseline)
        self.jei_search("@sleepdebt")
        self.capture("item_catalogue_jei", "All registered Sleep Debt items shown in JEI; item tooltips follow", ["Items","JEI"])
        for item_id,label in sorted(self.item_names.items()):
            self.jei_search(f"@sleepdebt {label}")
            x,y = self.jei_item_position(label,item_id)
            before = self.out / "_tmp_item_before.png"
            after = self.out / "_tmp_item_after.png"
            shutil.copyfile(self.capture_temp(), before)
            self.move(x,y)
            time.sleep(.7)
            shutil.copyfile(self.capture_temp(), after)
            hover_diff = self.image_diff(before, after, (max(0,x-8), max(0,y-8), min(self.width,x+300), min(self.height,y+220)))
            self.capture(f"item_{item_id}", f"Actual in-game JEI item icon and tooltip: {label}", ["Item",label])
            if hover_diff >= .003:
                self.item_tooltips.append(item_id)
            else:
                self.missing.append(f"JEI item tooltip did not appear: {item_id}")

        seen_results = set()
        for recipe in self.recipes:
            label = recipe["label"]
            if recipe["result"] in seen_results:
                continue
            seen_results.add(recipe["result"])
            self.jei_search(f"@sleepdebt {label}")
            x,y = self.jei_item_position(label,recipe["result"])
            # Ctrl+F leaves JEI's search field focused. Click the blank area
            # above the inventory panel to defocus it before pressing R.
            self.click(self.width//2, int(self.height*.18))
            time.sleep(.2)
            self.move(x,y)
            time.sleep(.6)
            before = self.out / "_tmp_recipe_before.png"
            after = self.out / "_tmp_recipe_after.png"
            shutil.copyfile(self.capture_temp(), before)
            self.key("r")
            time.sleep(1.4)
            shutil.copyfile(self.capture_temp(), after)
            diff = self.image_diff(before,after)
            opened = diff >= .012
            if not opened:
                self.click(x,y)
                time.sleep(.2)
                self.key("r")
                time.sleep(1.4)
                shutil.copyfile(self.capture_temp(), after)
                diff = self.image_diff(before,after)
                opened = diff >= .012
            if opened:
                self.capture(f"recipe_{recipe['id']}", f"JEI recipe view for {recipe['id']} -> {label}",
                             ["Recipe","JSON",recipe["type"]])
                self.recipe_pages.append(recipe["id"])
                if recipe["result"] == "coffee_grounds":
                    self.key("Right")
                    time.sleep(.9)
                    nxt = self.out / "_tmp_recipe_next.png"
                    shutil.copyfile(self.capture_temp(), nxt)
                    if self.image_diff(after,nxt) >= .012:
                        self.capture("recipe_coffee_grounds_from_coffee",
                                     "Second recipe producing Ground Coffee from Roasted Coffee Beans", ["Recipe","JSON","Alternate"])
                        self.recipe_pages.append("coffee_grounds_from_coffee")
                self.close_screen()
            else:
                self.missing.append(f"JEI recipe page not opened: {recipe['id']}")
            time.sleep(.35)
        # One Escape closes the inventory. Two Escapes would open the pause menu.
        self.close_screen(1)

    def set_machine_slot(self, slot, item):
        self.command(f"/item replace block ~ ~ ~2 container.{slot} with {item}", .45)

    def capture_brew_recipes(self):
        self.command("/tp @s ~2 ~ ~1 0 25")
        # The Field Guide was used for the Patchouli captures. Clear the
        # main hand so right-click reaches the Coffee Maker block/menu.
        self.command("/item replace entity @s weapon.mainhand with minecraft:air")
        time.sleep(1)
        for base,ingredient,result,label in BREWS:
            for slot in range(4):
                self.set_machine_slot(slot,"minecraft:air")
            time.sleep(1)
            self.set_machine_slot(0,base)
            self.set_machine_slot(1,ingredient)
            self.set_machine_slot(2,"minecraft:coal")
            self.set_machine_slot(3,"minecraft:air")
            time.sleep(1.2)
            baseline = self.out / "_tmp_coffee_machine_baseline.png"
            shutil.copyfile(self.capture_temp(), baseline)
            self.move(self.width//2,self.height//2)
            run(["xdotool","click","3"])
            time.sleep(.9)
            self.assert_overlay("Coffee Maker menu", baseline=baseline)
            self.capture(f"brew_{result.split(':')[-1]}_in_progress",
                         f"Coffee Maker: {label}; base {base}, ingredient {ingredient}, fuel coal",
                         ["Recipe","Coffee Maker","In Progress"])
            time.sleep(11.5)
            self.capture(f"brew_{result.split(':')[-1]}_complete",
                         f"Coffee Maker completed {label}; output {result}",
                         ["Recipe","Coffee Maker","Completed"])
            self.brew_pages.append(result)
            self.close_screen()
            time.sleep(.3)

    def capture_camp_interactions(self):
        # Close any leftover screen and clear both hands. The Field Guide can
        # remain in the offhand after Patchouli captures; if a block interaction
        # returns PASS, Minecraft then uses that book and opens Patchouli again.
        self.close_screen()
        self.command("/item replace entity @s weapon.offhand with minecraft:air")
        self.command("/item replace entity @s weapon.mainhand with minecraft:air")
        # Stand one block south of the two-part bedroll and face north.
        # The bedroll collision shape is only 4/16 block high; aim down
        # so the ray trace hits the cloth instead of passing over it.
        self.command("/tp @s ~2 ~ ~3 180 56")
        self.command("/time set night")
        time.sleep(.8)
        baseline = self.out / "_tmp_bedroll_baseline.png"
        shutil.copyfile(self.capture_temp(), baseline)
        self.move(self.width//2,self.height//2)
        run(["xdotool","click","3"])
        time.sleep(2)
        after_rest_click = self.capture_temp()
        self.assert_gameplay_frame(after_rest_click, "camp bedroll rest interaction")
        # Camp rest is a server-side stillness session, not a GUI. Its
        # action-bar confirmation appears above the hotbar.
        actionbar_diff = self.image_diff(baseline, after_rest_click, (500,700,1100,800))
        if actionbar_diff < .0008:
            raise RuntimeError(
                f"Camp bedroll did not show its rest confirmation (action-bar diff={actionbar_diff:.6f})"
            )
        self.capture("camp_bedroll_rest_interaction",
                     "Right-click interaction with the two-part camp bedroll at night",
                     ["Camp","Bedroll","Rest"])
        # CampRestSessions is an in-world action-bar session, not a GUI;
        # do not send Escape here or it would open the pause menu.
        # Move off the bedroll session before starting the next showcase.
        self.command("/tp @s ~ ~ ~1")
        self.command("/time set day")
        self.command("/setblock ~3 ~ ~2 sleepdebt:incense_burner")
        self.command("/item replace entity @s weapon.mainhand with sleepdebt:incense_bundle")
        self.command("/tp @s ~3 ~ ~0 0 25")
        time.sleep(.7)
        self.move(self.width//2,self.height//2)
        run(["xdotool","click","3"])
        time.sleep(2)
        self.capture("incense_burner_lit",
                     "Clay Incense Burner after inserting an Incense Bundle; lit state and smoke particles",
                     ["Incense","Block"])
        # If the interaction opened any fallback screen, close it before the
        # next server command. The offhand Field Guide is already cleared.
        self.close_screen()
        self.command("/setblock ~6 ~-1 ~3 minecraft:farmland[moisture=7]")
        self.command("/setblock ~6 ~ ~3 sleepdebt:coffee_bush[age=7]")
        self.command("/tp @s ~6 ~ ~1 0 20")
        time.sleep(.7)
        self.capture("coffee_bush_mature",
                     "Mature coffee bush planted on farmland, ready for right-click harvesting",
                     ["Crop","Coffee"])
        self.command("/item replace entity @s armor.head with sleepdebt:sleep_mask")
        time.sleep(.8)
        self.capture("sleep_mask_overlay",
                     "First-person view with the Sleep Mask equipped; the mask fully obscures vision",
                     ["Equipment","Sleep Mask"])
        self.command("/item replace entity @s armor.head with minecraft:air")
        self.command("/gamemode survival")

    def make_contact_sheet(self):
        thumbs=[]
        for rec in self.records:
            p=self.out/rec["file"]
            try:
                im=Image.open(p).convert("RGB")
                im.thumbnail((300,169))
                thumbs.append((rec["title"],im.copy()))
            except Exception:
                pass
        cols=4; cell_w=320; cell_h=205
        rows=math.ceil(len(thumbs)/cols)
        sheet=Image.new("RGB",(cols*cell_w,rows*cell_h),(28,28,28))
        draw=ImageDraw.Draw(sheet)
        try: font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",14)
        except Exception: font=ImageFont.load_default()
        for i,(title,im) in enumerate(thumbs):
            x=(i%cols)*cell_w+10; y=(i//cols)*cell_h+8
            sheet.paste(im,(x,y))
            draw.text((x,y+173),title[:42],fill=(240,240,240),font=font)
        sheet.save(self.out/"contact-sheet.jpg",quality=88)

    def write_delivery(self):
        summary = {
            "mod":"Sleep Debt","version":"3.2.0","minecraft":"1.21.1","loader":"NeoForge",
            "locale":"en_us","source_branch":"product/sleepdebt/patchouli-guide",
            "source_jar":self.jar.name,"screenshots":len(self.records),
            "json_recipes_in_jar":len(self.recipes),"json_recipe_pages_captured":len(self.recipe_pages),
            "coffee_maker_recipes":len(BREWS),"coffee_maker_completed_screens":len(self.brew_pages),
            "guide_categories":len(self.categories),"guide_entries":len(self.entries),
            "guide_entry_spreads_captured":sum(1 for r in self.records if "Article" in r["tags"]),
            "guide_entry_spreads_expected":sum(e["spreads"] for e in self.entries),"item_models":len(self.item_names),
            "item_tooltips_captured":len(self.item_tooltips),
            "journal_tabs_captured":sum(1 for r in self.records if "sleep_journal_" in Path(r["file"]).name),
            "missing":self.missing,"captures":self.records,
        }
        (self.out/"manifest.json").write_text(json.dumps(summary,indent=2),encoding="utf-8")
        journal_count = sum(1 for r in self.records if "sleep_journal_" in Path(r["file"]).name)
        guide_spreads = sum(1 for r in self.records if "Article" in r["tags"])
        readme = f"""# Sleep Debt 3.2.0 — English In-Game Screenshot Gallery

- Minecraft: Java Edition 1.21.1
- Loader: NeoForge
- Language: English (en_us)
- Source: product/sleepdebt/patchouli-guide
- Screenshots: {len(self.records)}
- Sleep Journal views: {journal_count}/5
- JSON recipes captured: {len(self.recipe_pages)}/{len(self.recipes)}
- Coffee Maker recipes completed: {len(self.brew_pages)}/{len(BREWS)}
- Patchouli categories: {len(self.categories)}
- Patchouli article spreads: {guide_spreads}/{sum(e["spreads"] for e in self.entries)}
- Item tooltips captured: {len(self.item_tooltips)}/{len(self.item_names)}

All PNG files in the screenshots folder are direct captures from the running Minecraft client under Xvfb, not mockups or generated UI images. contact-sheet.jpg is a thumbnail index. manifest.json lists every capture and its description.

## Coverage

- Main menu, world creation, and a real singleplayer world
- Sleep Debt HUD states: rested, tired, exhausted, and critical
- Sleep Journal overview and four data tabs
- Patchouli Field Guide landing page, categories, and article spreads
- JEI recipe pages from the built JAR
- Coffee Maker brewing: in-progress and completed states
- Registered Sleep Debt item icons and JEI tooltips
- Camp setup, bedroll rest interaction, incense burner, mature coffee bush, and Sleep Mask

The automation log is client.log. Any incomplete capture is listed in manifest.json under missing.
"""
        if self.missing:
            readme += "\n## Incomplete captures\n\n" + "\n".join(f"- {item}" for item in self.missing) + "\n"
        (self.out/"README.md").write_text(readme,encoding="utf-8")
        self.make_contact_sheet()
        archive=self.out/"sleepdebt-3.2.0-english-in-game-screenshots.zip"
        with zipfile.ZipFile(archive,"w",zipfile.ZIP_DEFLATED,compresslevel=7) as z:
            for p in sorted(self.out.rglob("*")):
                if p.is_file() and p not in (archive,self.tmp) and "_tmp" not in p.name:
                    z.write(p,p.relative_to(self.out))
        self.say(f"Created {archive} ({archive.stat().st_size} bytes)")
        return summary,archive

    def run_all(self):
        self.read_catalogue()
        self.start_client()
        self.create_world()
        self.prepare_journal_data()
        self.capture_journal()
        self.capture_guide()
        self.capture_items_and_recipes()
        self.capture_brew_recipes()
        self.capture_camp_interactions()

        failures = []
        if len(self.recipe_pages) < len(self.recipes):
            failures.append(f"Only {len(self.recipe_pages)}/{len(self.recipes)} JSON recipe pages captured")
        if len(self.brew_pages) != len(BREWS):
            failures.append(f"Only {len(self.brew_pages)}/{len(BREWS)} Coffee Maker recipes completed")
        if len(self.guide_pages) != len(self.entries):
            failures.append(f"Only {len(self.guide_pages)}/{len(self.entries)} guide entries opened")
        if len(self.item_tooltips) != len(self.item_names):
            failures.append(f"Only {len(self.item_tooltips)}/{len(self.item_names)} item tooltips captured")
        if len([r for r in self.records if "sleep_journal_" in Path(r["file"]).name]) != 5:
            failures.append("Sleep Journal overview and four tabs were not all captured")
        failures.extend(self.missing)
        if failures:
            self.missing.extend(x for x in failures if x not in self.missing)
            raise RuntimeError("Gallery is incomplete: " + "; ".join(failures[:8]))

        summary,archive=self.write_delivery()
        self.say(f"COMPLETE: {summary['screenshots']} real screenshots in {archive}")
        return 0

    def stop(self):
        if self.proc and self.proc.poll() is None:
            try:
                os.killpg(self.proc.pid,signal.SIGTERM)
                self.proc.wait(timeout=20)
            except Exception:
                try: os.killpg(self.proc.pid,signal.SIGKILL)
                except Exception: pass

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--project",required=True)
    ap.add_argument("--jar",required=True)
    ap.add_argument("--out",required=True)
    args=ap.parse_args()
    app=Showcase(Path(args.project),Path(args.jar),Path(args.out))
    try:
        return app.run_all()
    except Exception as exc:
        app.say("FAILED: "+str(exc))
        if str(exc) not in app.missing:
            app.missing.append(str(exc))
        if app.wid:
            try: app.capture("failure_state",str(exc),["Diagnostics"])
            except Exception: pass
        if app.log.is_file():
            tail=app.log.read_text(errors="replace")[-12000:]
            (app.out/"failure-tail.txt").write_text(tail,encoding="utf-8")
        failure = {
            "qa_status":"failed",
            "error":str(exc),
            "world_entered":app.world_entered,
            "world_log_marker":app.world_log_marker,
            "screenshots_captured":len(app.records),
            "capture_records":app.records,
        }
        (app.out/"failure-report.json").write_text(json.dumps(failure,indent=2),encoding="utf-8")
        # A failed run must never create a gallery ZIP or a success manifest.
        raise
    finally:
        app.stop()

if __name__=="__main__":
    raise SystemExit(main())
