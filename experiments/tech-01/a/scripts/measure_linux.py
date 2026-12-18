#!/usr/bin/env python3
"""Time an explicit trusted smoke command on Linux; never print environment values or JVM arguments."""
import argparse
import json
import os
from pathlib import Path
import resource
import subprocess
import sys
import time
from datetime import datetime, timezone


def inventory(root):
    size = count = 0
    if root.is_dir():
        for base, directories, files in os.walk(root, followlinks=False):
            directories[:] = [name for name in directories if not (Path(base) / name).is_symlink()]
            for name in files:
                path = Path(base) / name
                try:
                    if not path.is_symlink() and path.is_file():
                        size += path.stat().st_size
                        count += 1
                except FileNotFoundError:  # JVM caches can release lock files.
                    continue
    return {"regular_files": count, "logical_bytes": size}


def caches(root):
    return {key: inventory(root / subpath) for key, subpath in (
        ("whole_home", "."), ("dependencies", "caches/modules-2"), ("wrapper", "wrapper/dists"))}


def stat_snapshot():
    """Collect PID/parent/session/resident-page fields, never command lines or environments."""
    for entry in Path("/proc").iterdir():
        if not entry.name.isdecimal():
            continue
        try:
            # comm can contain spaces and parentheses; field 3 begins after the final closing parenthesis.
            fields = (entry / "stat").read_text(errors="replace").rsplit(")", 1)[1].split()
            yield int(entry.name), (int(fields[1]), int(fields[3]), int(fields[21]))
        except (FileNotFoundError, ProcessLookupError, PermissionError, IndexError, ValueError):
            continue


def process_tree_rss(root_pid):
    """Sum RSS across the launch session and visible descendants of those processes."""
    snapshot = dict(stat_snapshot())
    members = {root_pid} | {pid for pid, (_, session, _) in snapshot.items() if session == root_pid}
    while True:
        added = {pid for pid, (parent, _, _) in snapshot.items() if parent in members} - members
        if not added:
            break
        members.update(added)
    pages = [snapshot[pid][2] for pid in members if pid in snapshot and snapshot[pid][2] > 0]
    return sum(pages) * os.sysconf("SC_PAGE_SIZE") // 1024, len(pages)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--label", choices=["cold", "warm", "offline", "sanity"], required=True)
    p.add_argument("--record", type=Path, required=True, help="New JSON file outside the repository.")
    p.add_argument("command", nargs=argparse.REMAINDER)
    a = p.parse_args()
    cmd = a.command[1:] if a.command[:1] == ["--"] else a.command
    if not cmd or not os.environ.get("GRADLE_USER_HOME") or not sys.platform.startswith("linux"):
        p.error("Linux, an explicit GRADLE_USER_HOME and a command after -- are required.")
    home = Path(os.environ["GRADLE_USER_HOME"]).resolve()
    before = caches(home)
    if a.label == "cold" and before["whole_home"]["regular_files"]:
        p.error("Cold phase requires an unused Gradle user home; refusing a mislabeled run.")
    utc = datetime.now(timezone.utc).isoformat(timespec="milliseconds")
    with a.record.open("x", encoding="utf-8") as out:
        start = time.monotonic_ns()
        proc = subprocess.Popen(cmd, start_new_session=True)
        n = high = most_readable = 0
        while True:
            rss, count = process_tree_rss(proc.pid)
            if count:
                n += 1
                high, most_readable = max(high, rss), max(most_readable, count)
            try:
                rc = proc.wait(timeout=0.2)
                break
            except subprocess.TimeoutExpired:
                pass
        elapsed = (time.monotonic_ns() - start) / 1e9
        data = {"label": a.label, "utc_start": utc, "elapsed_s": round(elapsed, 3), "exit": rc,
                "sampled_tree_peak_rss_kib": high if n else None, "readable_rss_samples": n,
                "max_sampled_processes": most_readable, "nominal_sample_interval_s": 0.2,
                "rss_source": "proc_stat_resident_pages_by_launch_session_and_descendants",
                "largest_reaped_child_maxrss_kib": resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss,
                "cache_before": before, "cache_after": caches(home)}
        json.dump(data, out, indent=2, sort_keys=True)
        out.write("\n")
    return rc if rc >= 0 else 128 - rc


if __name__ == "__main__":
    sys.exit(main())
