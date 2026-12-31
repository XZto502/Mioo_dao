"""Summarize the complete gfxinfo histograms and process memory from measure-mixed-use.py."""
import argparse
import csv
import json
import statistics
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "app" / "build" / "mixed-run"
SCROLL = {"forum_scroll", "forum_more", "thread_scroll", "thread_fling"}


def read_rows(folder):
    rows = []
    with (folder / "events.jsonl").open(encoding="utf-8") as f:
        for line in f:
            if line.endswith("\n"):
                rows.append(json.loads(line))
    return rows


def quantile(histogram, q):
    remaining = q * sum(histogram.values())
    for duration, count in sorted(histogram.items()):
        remaining -= count
        if remaining <= 0:
            return duration


def metrics(rows):
    histogram = Counter()
    for row in rows:
        histogram.update({int(t): count for t, count in row["histogram"].items()})
    frames = sum(row["frames"] for row in rows)
    if not frames:
        return {}
    if frames != sum(histogram.values()):
        raise ValueError("Missing histogram samples")
    counts = {k: sum(row.get(k) or 0 for row in rows)
              for k in ("janky", "missed", "slow_ui", "slow_upload", "slow_draw")}
    counts.update({f"p{q}": quantile(histogram, q / 100) for q in (50, 90, 95, 99)})
    counts.update({f"ms{q}": sum(n for t, n in histogram.items() if t >= q) for q in (16, 32, 50, 100)})
    return dict(samples=len(rows), frames=frames,
                rate=round(100 * counts["janky"] / frames, 3),
                pct16=round(100 * counts["ms16"] / frames, 3),
                median_action_p95=statistics.median(row["p95"] for row in rows),
                max_action_p95=max(row["p95"] for row in rows), **counts)


def groups(items, key):
    result = defaultdict(list)
    for row in items:
        result[key(row)].append(row)
    return result


def memory_stats(measurements):
    result = dict(samples=len(measurements))
    for name in ("pss", "rss", "java", "native", "graphics", "activities", "roots", "views"):
        values = [row[name] for row in measurements if row[name] is not None]
        if values:
            unit = 1024 if name in ("pss", "rss", "java", "native", "graphics") else 1
            result[name] = round(statistics.median(values) / unit, 1)
            result["max_" + name] = round(max(values) / unit, 1)
    return result


def write_table(folder, name, rows):
    if not rows:
        return
    keys = list(dict.fromkeys(key for row in rows for key in row))
    with (folder / name).open("w", newline="", encoding="utf-8-sig") as f:
        writer = csv.DictWriter(f, keys)
        writer.writeheader()
        writer.writerows(rows)


def summarize(folder):
    rows = read_rows(folder)
    # Fixed-round transition probes have no planned duration.
    split = (rows[0]["minutes"] * 60 if "minutes" in rows[0] else max(1, rows[-1]["seconds"])) / 3
    def phase(row):
        return min(3, 1 + int(row.get("started", row["seconds"]) / split))
    samples = [r for r in rows if r["event"] == "sample" and r["valid"]]
    invalid = [r["index"] for r in rows if r["event"] == "sample" and not r["valid"]]
    visits = [r["thread"] for r in rows if r["event"] == "thread_ready"]
    switches = [r for r in rows if r["event"] == "board_ready"]
    memory = [r for r in rows if r["event"] == "memory"]
    images = [r for r in rows if r["event"] == "sample" and r["scenario"] == "image_open" and r["screen"] == "viewer"]
    info = dict(start=rows[0]["at"], end=rows[-1]["at"], seconds=rows[-1]["seconds"],
                status=rows[-1]["event"], invalid=invalid, switches=len(switches),
                boards=dict(Counter(r["board"] for r in switches)), visits=len(visits),
                distinct=len(set(visits)), images=len(images),
                sources=dict(Counter(r["source"] for r in images)),
                swipes=sum(r.get("swipes", 0) for r in rows if r["event"] == "sample"),
                rates=dict(Counter(r.get("hz") for r in samples)))
    controls = {r["cycle"] for r in rows if r["event"] == "thread_ready" and r.get("control")}
    frames_table, memories, segments = [], [], []
    def record_frame_group(label, selected, segment):
        if selected:
            frames_table.append(dict(phase=segment, scenario=label, **metrics(selected)))
    for segment in (0, 1, 2, 3):
        chosen = [r for r in samples if not segment or phase(r) == segment]
        record_frame_group("all", chosen, segment)
        record_frame_group("reading_scroll", [r for r in chosen if r["scenario"] in SCROLL], segment)
        for name, selected in groups(chosen, lambda r: r["scenario"]).items():
            record_frame_group(name, selected, segment)
        # Same image and thread; compare transitions separately from a changing reading viewport.
        for name, selected in groups([r for r in chosen if r["cycle"] in controls and r.get("control")],
                                     lambda r: "fixed_" + r["scenario"]).items():
            record_frame_group(name, selected, segment)
        for checkpoint, selected in groups([r for r in memory if not segment or phase(r) == segment],
                                           lambda r: r["checkpoint"]).items():
            memories.append(dict(phase=segment, checkpoint=checkpoint, **memory_stats(selected)))
    if samples:
        # Direct standardization: use the same pooled distribution of frames over
        # scenario types for all phases. Exclude types missing from any phase.
        weights = Counter()
        for sample in samples:
            weights[sample["scenario"]] += sample["frames"]
        common = set(weights)
        for p in (1, 2, 3):
            common &= {r["scenario"] for r in frames_table if r["phase"] == p}
        if common:
            total = sum(weights[s] for s in common)
            for p in (1, 2, 3):
                selection = [r for r in frames_table if r["phase"] == p and r["scenario"] in common]
                normalized = sum(weights[r["scenario"]] * r["janky"] / r["frames"] for r in selection)
                segments.append(dict(phase=p, rate=round(100 * normalized / total, 3)))
        info["common_scenarios"] = sorted(common)
    info["standardized"] = segments
    by_minute = [dict(minute=minute, **metrics(selection)) for minute, selection in
                 groups(samples, lambda r: int(r["started"] // 60) + 1).items()]
    write_table(folder, "frames.csv", frames_table)
    write_table(folder, "memory.csv", memories)
    write_table(folder, "minutes.csv", by_minute)
    write_table(folder, "windows.csv", [
        dict(index=r["index"], started=r["started"], board=r["board"],
             scenario=r["scenario"], gpu95=r["gpu95"], hz=r["hz"], **metrics([r]),
             **{k: r.get(k) for k in ("ui_to_sync_p95", "issue_to_swap_p95", "present_pairs",
                                      "present_p50", "present_p95", "present_over_16")})
        for r in samples
    ])
    write_table(folder, "memory-samples.csv", [
        dict(seconds=r["seconds"], checkpoint=r["checkpoint"],
             **{k + "_MiB": round(r[k] / 1024, 1) for k in ("pss", "java", "native", "graphics") if r[k] is not None})
        for r in memory
    ])
    report = dict(info=info, frames=frames_table, memory=memories, minutes=by_minute)
    (folder / "summary.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, nargs="?")
    args = parser.parse_args()
    if args.folder is None:
        runs = sorted(ROOT.glob("*/events.jsonl"))
        if not runs:
            parser.error("No measurements found. Run measure-mixed-use.py first.")
        args.folder = runs[-1].parent
    path = args.folder
    result = summarize(path)
    print(json.dumps(result["info"], ensure_ascii=True))
    for row in result["frames"]:
        if row["scenario"] == "all" or row["phase"] == 0:
            print(row["phase"], row["scenario"], row["samples"], row["frames"], row["janky"],
                  row["rate"], row["p95"], row["p99"], row["ms32"])
