"""Split drawer opening, board selection and pinned-thread entry on the same Beta device."""
import argparse
import csv
import importlib.util
import os
import subprocess
import time
from pathlib import Path

spec = importlib.util.spec_from_file_location("mixed", Path(__file__).with_name("measure-mixed-use.py"))
mixed = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mixed)
PIN = "52752005"


class Transitions(mixed.Run):
    def __init__(self, args):
        root = mixed.ROOT.parent / "transition-check" / args.label
        super().__init__(args, output_root=root, boards=("综合版1", "技术宅"))
        self.rounds = args.rounds
        self.screenshots = args.screenshots

    def frame_stats(self, name):
        raw = super().frame_stats(name)
        path = self.output / f"{self.samples + 1:02d}-{name}.csv"
        with path.open("w", newline="") as stream:
            writer = csv.writer(stream)
            header = None
            for line in raw.splitlines():
                if header is None and line.startswith("Flags,"):
                    header = line.rstrip(",").split(",")
                    writer.writerow(header)
                elif header and line.startswith("0,"):
                    writer.writerow(line.rstrip(",").split(","))
        return raw

    def capture(self, name):
        if self.cycle != 1 or not self.screenshots:
            return
        self.guard()
        png = subprocess.check_output([self.adb, "-s", self.serial, "exec-out", "screencap", "-p"], timeout=10)
        self.guard()
        (self.output / (name + ".png")).write_bytes(png)

    def select(self, nodes, target):
        btn = mixed.lookup(nodes, "content-desc", "切换板块")
        if btn is None or mixed.kind(nodes) != "forum" or mixed.current_board(nodes) == target:
            raise RuntimeError("Expected a different loaded board")
        def show():
            self.tap(btn)
            time.sleep(.38)
        self.board = target
        drawer = self.measure("drawer_open", show, "drawer")
        if mixed.kind(drawer) != "drawer":
            raise RuntimeError("Missing drawer")
        if target == "综合版1":
            self.capture("drawer")
        row = next(n for n in drawer if mixed.text(n) == target and mixed.bounds(n)[2] <= 780)
        def choose():
            self.tap(row)
            time.sleep(.88)
        board = self.measure("board_apply", choose, "forum")
        if mixed.kind(board) != "forum" or mixed.current_board(board) != target:
            raise RuntimeError("Board not confirmed")
        self.log("board_ready")
        return board

    def run(self):
        nodes = self.tree()
        if mixed.kind(nodes) != "forum" or mixed.current_board(nodes) != "技术宅":
            raise RuntimeError("Start on 技术宅")
        for self.cycle in range(1, self.rounds + 1):
            nodes = self.select(nodes, "综合版1")
            self.capture("board")
            card = next(c for c in mixed.cards(nodes) if c[0] == PIN)
            def enter():
                self.input("tap", *card[1])
                time.sleep(1.1)
            detail = self.measure("thread_open", enter, "thread", thread=PIN)
            if mixed.kind(detail) != "thread":
                raise RuntimeError("Thread not loaded")
            self.log("thread_ready", thread=PIN)
            self.capture("thread")
            def leave():
                self.back()
                time.sleep(.72)
            nodes = self.measure("thread_back", leave, "forum")
            if mixed.current_board(nodes) != "综合版1":
                raise RuntimeError("Failed to return to the board")
            nodes = self.select(nodes, "技术宅")
        self.mem("end")
        self.log("finish", samples=self.samples)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("label", choices=("base", "candidate", "warm", "base-warm"))
    parser.add_argument("--rounds", type=int, default=4)
    parser.add_argument("--screenshots", action="store_true", help="Save first-round UI comparisons locally")
    parser.add_argument("--adb", type=Path, default=Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe")
    args = parser.parse_args()
    if args.rounds < 1:
        parser.error("Use at least one round")
    job = Transitions(args)
    try:
        job.run()
    except Exception as error:
        job.log("stop", reason=str(error))
        raise
