"""Read-only mixed navigation test for the installed Mioo Beta on a 1080 x 2400 phone.

Start on a forum list with the selected boards visible in the navigation drawer.
No app restarts, no system changes, and no UI input outside the foreground Beta.
"""
import argparse
import json
import math
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from collections import Counter
from datetime import datetime
from pathlib import Path

PKG = "com.mioo.dao.beta"
MAIN = PKG + "/com.mioo.dao.MainActivity"
BOARDS = ("综合版1", "欢乐恶搞", "技术宅", "东方Project", "技术支持")
CARD_IDS = ("forum_thread_card", "forum_long_thread_card")
ROOT = Path(__file__).resolve().parent.parent / "app" / "build" / "mixed-run"


def now():
    return datetime.now().astimezone().isoformat(timespec="seconds")


def bounds(node):
    return tuple(int(s) for s in re.findall(r"\d+", node.get("bounds", "")))


def text(node):
    return node.get("text", "")


def desc(node):
    return node.get("content-desc", "")


def lookup(nodes, attr, target):
    return next((node for node in nodes if node.get(attr) == target), None)


def kind(nodes):
    tags = {n.get("resource-id") for n in nodes}
    labels = {desc(n) for n in nodes}
    if "关闭" in labels and ("旋转与镜像" in labels or "保存图片" in labels):
        return "viewer"
    if "关闭导航菜单" in labels:
        return "drawer"
    if "thread_reading_list" in tags:
        return "thread"
    if "forum_board_list" in tags and "切换板块" in labels:
        return "forum"
    if "串内搜索" in labels and "跳转页码" in labels:
        return "thread_pending"
    if "切换板块" in labels:
        return "forum_pending"
    return "unexpected"


def current_board(nodes):
    return next((text(n) for n in nodes if text(n) in BOARDS and bounds(n)[1] < 300), None)


def cards(nodes):
    result = []
    for card in nodes:
        if card.get("resource-id") not in CARD_IDS:
            continue
        for n in card.iter("node"):
            number = re.fullmatch(r"No\.(\d+)", text(n))
            if not number:
                continue
            x, y, right, bottom = bounds(n)
            if x > 745 and 320 < y < 1830 and bottom - y > 26:
                result.append((number[1], (700, (y + bottom) // 2), card))
                break
    return result


def image_in(nodes):
    for n in nodes:
        if n.get("class") != "android.widget.ImageView" or desc(n) not in ("串附图", "回复附图"):
            continue
        x, y, r, b = bounds(n)
        if r - x >= 96 and b - y >= 94 and 370 <= (y+b)//2 <= 1850 and (x+r)//2 < 850:
            return n
    return None


def recent_frame_times(raw):
    """Supplement the complete histogram with paired timestamps from the rolling frame buffer."""
    fields = None
    ui, render, present = [], [], []
    prev = None
    for line in raw.splitlines():
        if line.startswith("Flags,"):
            fields = line.split(",")
            prev = None
        elif fields and line.startswith("0,"):
            row = dict(zip(fields, line.split(",")))
            try:
                start, sync, issue, swap, shown = (
                    int(row[k]) for k in ("IntendedVsync", "SyncQueued", "IssueDrawCommandsStart",
                                          "SwapBuffers", "DisplayPresentTime")
                )
            except (KeyError, ValueError):
                prev = None
                continue
            if 0 < start <= sync <= issue <= swap < start + 1_000_000_000:
                ui.append(sync - start)
                render.append(swap - issue)
            # Last entries can contain stale presentation timestamps from the previous ring wrap.
            if not (0 < start <= shown < start + 1_000_000_000):
                prev = None
                continue
            if prev and 0 < start - prev[0] < 50_000_000 and shown > prev[1]:
                present.append(shown - prev[1])
            prev = start, shown

    def percentile(values, q):
        return round(sorted(values)[math.ceil(len(values) * q) - 1] / 1e6, 2) if values else None

    return dict(ui_to_sync_p95=percentile(ui, .95), issue_to_swap_p95=percentile(render, .95),
                present_pairs=len(present), present_p50=percentile(present, .50),
                present_p95=percentile(present, .95), present_over_16=sum(x >= 16_000_000 for x in present))


def stats(raw):
    def value(label):
        match = re.search(r"^" + re.escape(label) + r"\s*(\d+)", raw, re.M)
        return int(match[1]) if match else None
    h = re.search(r"^HISTOGRAM: (.*)$", raw, re.M)
    hist = {int(ms): int(n) for ms, n in re.findall(r"(\d+)ms=(\d+)", h[1]) if int(n)} if h else {}
    fields = re.search(r"^Flags,.*FrameInterval,.*$", raw, re.M)
    rates = Counter()
    if fields:
        idx = fields[0].split(",").index("FrameInterval")
        for line in raw.splitlines():
            if line.startswith("0,"):
                pieces = line.split(",")
                if len(pieces) > idx and pieces[idx].isdigit() and int(pieces[idx]) > 0:
                    rates[round(1e9 / int(pieces[idx]))] += 1
    return dict(frames=value("Total frames rendered:"), janky=value("Janky frames:"),
                missed=value("Number Frame deadline missed:"), slow_ui=value("Number Slow UI thread:"),
                slow_upload=value("Number Slow bitmap uploads:"), slow_draw=value("Number Slow issue draw commands:"),
                p95=value("95th percentile:"), p99=value("99th percentile:"),
                gpu95=value("95th gpu percentile:"), histogram=hist, hz=rates.most_common(1)[0][0] if rates else None,
                **recent_frame_times(raw))


class Run:
    def __init__(self, args, *, output_root=None, boards=BOARDS):
        self.adb = str(args.adb)
        devices = subprocess.check_output([self.adb, "devices"], text=True)
        ready = re.findall(r"^(\S+)\s+device\s*$", devices, re.M)
        if len(ready) != 1:
            raise RuntimeError("Expected one authorized Android device")
        self.serial = ready[0]
        if "1080x2400" not in self.shell("wm", "size"):
            raise RuntimeError("Gesture geometry does not match device")
        self.pid = self.shell("pidof", PKG).strip()
        self.guard()
        self.output = (output_root or ROOT) / datetime.now().strftime("%Y%m%d-%H%M%S")
        self.output.mkdir(parents=True)
        self.duration = getattr(args, "minutes", 0) * 60
        self.board = ""
        self.cycle = 0
        self.seen = Counter()
        self.samples = 0
        self.start = time.monotonic()
        limit = dict(minutes=args.minutes) if self.duration else dict(rounds=args.rounds)
        self.log("start", pid=self.pid, package=PKG, boards=boards, **limit)
        self.mem("baseline")

    def adb_cmd(self, *cmd):
        result = subprocess.run([self.adb, "-s", self.serial, *cmd], capture_output=True, timeout=18)
        if result.returncode:
            raise RuntimeError("ADB failed during " + cmd[0])
        return result.stdout.decode("utf-8", errors="replace")

    def shell(self, *args):
        return self.adb_cmd("shell", *args)

    def guard(self):
        focus = self.shell("dumpsys", "window")
        if not re.search(r"mCurrentFocus=Window\{[^\n}]*\s" + re.escape(MAIN) + r"\}", focus):
            raise RuntimeError("Beta lost focus; input stopped")

    def elapsed(self):
        return round(time.monotonic() - self.start, 2)

    def log(self, event, **fields):
        row = dict(at=now(), seconds=self.elapsed(), cycle=self.cycle, board=self.board, event=event, **fields)
        with (self.output / "events.jsonl").open("a", encoding="utf-8") as stream:
            stream.write(json.dumps(row, ensure_ascii=False) + "\n")
        if event in ("start", "board_ready", "finish", "stop", "mismatch", "no_card"):
            print(json.dumps(row, ensure_ascii=True), flush=True)

    def mem(self, checkpoint):
        if self.shell("pidof", PKG).strip() != self.pid:
            raise RuntimeError("App process changed")
        raw = self.shell("dumpsys", "meminfo", PKG)
        def val(key):
            match = re.search(re.escape(key) + r":\s+(\d+)", raw)
            return int(match[1]) if match else None
        self.log("memory", checkpoint=checkpoint, pss=val("TOTAL PSS"), rss=val("TOTAL RSS"),
                 java=val("Java Heap"), native=val("Native Heap"), graphics=val("Graphics"),
                 views=val("Views"), roots=val("ViewRootImpl"), activities=val("Activities"))

    def tree(self):
        for _ in range(3):
            self.guard()
            raw = self.adb_cmd("exec-out", "uiautomator", "dump", "/dev/tty")
            m = re.search(r"<hierarchy.*?</hierarchy>", raw, re.S)
            if m:
                nodes = list(ET.fromstring(m[0]).iter("node"))
                selected = [n for n in nodes if n.get("package") == PKG]
                if selected and kind(selected) != "unexpected":
                    return selected
            time.sleep(.6)
        raise RuntimeError("Could not verify a supported Beta screen")

    def input(self, *cmd):
        self.guard()
        self.shell("input", *map(str, cmd))

    def tap(self, node):
        x, y, r, b = bounds(node)
        self.input("tap", (x+r)//2, (y+b)//2)

    def back(self):
        self.input("keyevent", "KEYCODE_BACK")

    def swipe(self, down=True, duration=470):
        a, b = (1760, 615) if down else (635, 1770)
        self.input("swipe", 546, a, 546, b, duration)

    def frame_stats(self, name):
        return self.shell("dumpsys", "gfxinfo", PKG, "framestats")

    def measure(self, name, action, expected, **fields):
        self.guard()
        self.shell("dumpsys", "gfxinfo", PKG, "reset")
        began = self.elapsed()
        action()
        nodes = self.tree()
        if kind(nodes).endswith("_pending"):
            time.sleep(1.2)
            nodes = self.tree()
        screen = kind(nodes)
        raw = self.frame_stats(name)
        record = stats(raw)
        self.samples += 1
        valid = bool(screen == expected and record["frames"] and sum(record["histogram"].values()) == record["frames"])
        self.log("sample", scenario=name, started=began, screen=screen, valid=valid,
                 index=self.samples, **fields, **record)
        # Keep only app rendering counters. No screenshots, post text, or XML are stored.
        if screen != expected:
            self.log("mismatch", scenario=name, screen=screen, expected=expected)
        return nodes

    def switch(self, nodes, target):
        prior = current_board(nodes)
        button = lookup(nodes, "content-desc", "切换板块")
        if button is None:
            raise RuntimeError("No board selector")
        def choose():
            self.tap(button)
            time.sleep(.38)
            drawer = self.tree()
            if kind(drawer) != "drawer":
                raise RuntimeError("Expected board drawer")
            options = [n for n in drawer if text(n) == target and bounds(n)[2] <= 780]
            if not options:
                raise RuntimeError("Expected board not visible in drawer")
            self.tap(options[0])
            time.sleep(.88)
        self.board = target
        result = self.measure("board_switch", choose, "forum", previous=prior)
        if kind(result) == "forum_pending":
            time.sleep(2)
            result = self.tree()
        if kind(result) != "forum" or current_board(result) != target:
            raise RuntimeError("Board switch not confirmed")
        self.log("board_ready", previous=prior)
        return result

    def picture(self, nodes, image, source, control=False):
        parent = kind(nodes)
        def show():
            self.tap(image)
            time.sleep(1.15)
        viewed = self.measure("image_open", show, "viewer", source=source, control=control)
        if kind(viewed) == parent:
            return viewed
        if kind(viewed) != "viewer":
            raise RuntimeError("Unexpected thumbnail action")
        self.mem("viewer")
        def close():
            self.back()
            time.sleep(.55)
        closed = self.measure("image_close", close, parent, source=source, control=control)
        if kind(closed) != parent:
            raise RuntimeError("Image viewer did not return to the source")
        return closed

    def scroll(self, name, gestures, expected):
        def move():
            for forward, duration in gestures:
                self.swipe(forward, duration)
                time.sleep(.45 if duration >= 400 else .22)
            time.sleep(.7)
        return self.measure(name, move, expected, swipes=len(gestures))

    def visit(self, nodes, choice, control):
        number, point, _ = choice
        def open_card():
            self.input("tap", *point)
            time.sleep(1.1)
        nodes = self.measure("thread_open", open_card, "thread", thread=number, control=control)
        if kind(nodes) == "forum":
            return nodes
        if kind(nodes) == "thread_pending":
            time.sleep(1.5)
            nodes = self.tree()
        if kind(nodes) == "thread":
            self.seen[number] += 1
            self.log("thread_ready", thread=number, control=control)
            image = image_in(nodes)
            saw = False
            if image is not None and not control:
                nodes = self.picture(nodes, image, "thread")
                saw = True
            nodes = self.scroll("thread_scroll", [(True, 560), (True, 310), (True, 640), (False, 390)], "thread")
            if kind(nodes) != "thread":
                raise RuntimeError("Lost the thread list")
            image = image_in(nodes)
            if image is not None and not saw and not control:
                nodes = self.picture(nodes, image, "thread")
            if self.cycle % 3 == 2:
                nodes = self.scroll("thread_fling", [(True, 230), (True, 185), (False, 235)], "thread")
        if kind(nodes) not in ("thread", "thread_pending"):
            raise RuntimeError("Expected thread details before returning")
        def leave():
            self.back()
            time.sleep(.39)
            # Resume scrolling while the old detail screen is being retired.
            self.swipe(True, 440)
            time.sleep(.7)
        result = self.measure("return_scroll", leave, "forum", thread=number, control=control, swipes=1)
        if kind(result) != "forum" or current_board(result) != self.board:
            raise RuntimeError("Failed to return to the original board")
        self.mem("returned")
        return result

    def run(self):
        nodes = self.tree()
        if kind(nodes) != "forum":
            raise RuntimeError("Start from a loaded forum board list")
        offset = 1 if current_board(nodes) == BOARDS[0] else 0
        while self.elapsed() < self.duration:
            self.cycle += 1
            board = BOARDS[(self.cycle - 1 + offset) % len(BOARDS)]
            nodes = self.switch(nodes, board)
            self.mem("forum")
            if self.elapsed() >= self.duration:
                break
            # Revisit the same pinned picture and thread as a within-session control.
            control = board == "综合版1"
            pinned = next((c for c in cards(nodes) if c[0] == "52752005"), None)
            if control and pinned is None:
                nodes = self.scroll("return_top", [(False, 230), (False, 250)], "forum")
                pinned = next((c for c in cards(nodes) if c[0] == "52752005"), None)
            if control and pinned is not None:
                image = image_in(pinned[2].iter("node"))
                if image is not None:
                    nodes = self.picture(nodes, image, "forum", True)
                choice = next((c for c in cards(nodes) if c[0] == "52752005"), None)
                if choice:
                    nodes = self.visit(nodes, choice, True)
                    if self.elapsed() < self.duration:
                        nodes = self.scroll("return_top", [(False, 300)], "forum")
                    continue
            if self.cycle % 2 == 0:
                image = image_in(nodes)
                if image is not None:
                    nodes = self.picture(nodes, image, "forum")
            if self.elapsed() >= self.duration:
                break
            nodes = self.scroll("forum_scroll", [(True, 510), (True, 270), (True, 490), (False, 490)], "forum")
            if kind(nodes) != "forum":
                raise RuntimeError("Lost the board list")
            for _ in range(3):
                options = [c for c in cards(nodes) if c[0] not in ("69872510", "69655993", "9999999")]
                if options and any(not self.seen[c[0]] for c in options):
                    break
                nodes = self.scroll("forum_more", [(True, 440), (True, 510)], "forum")
            if self.elapsed() >= self.duration:
                break
            if self.cycle % 2:
                image = image_in(nodes)
                if image is not None:
                    nodes = self.picture(nodes, image, "forum")
            options = [c for c in cards(nodes) if c[0] not in ("69872510", "69655993", "9999999")]
            if not options:
                self.log("no_card")
                continue
            choice = min(options, key=lambda c: (self.seen[c[0]], image_in(c[2].iter("node")) is None))
            nodes = self.visit(nodes, choice, False)
        self.mem("end")
        self.log("finish", unique_threads=len(self.seen), visits=sum(self.seen.values()), samples=self.samples)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--minutes", type=float, default=30)
    parser.add_argument("--adb", type=Path, default=Path(os.environ.get("LOCALAPPDATA", ".")) / "Android/Sdk/platform-tools/adb.exe")
    args = parser.parse_args()
    if not math.isfinite(args.minutes) or args.minutes <= 0:
        parser.error("Use a positive duration")
    run = Run(args)
    try:
        run.run()
    except Exception as error:
        run.log("stop", reason=str(error))
        raise
