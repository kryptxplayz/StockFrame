"""Runs every StockFrame check for every Minecraft version and loader and writes one report.

For each version: every devshot scene, a boot WITHOUT each optional mod (and without all of them), and the
dedicated-server check. Each run's log and screenshots are kept in build/check/<version>/, with a contact sheet of all
screenshots (if Pillow is installed) and build/check/summary.md. Each Minecraft version runs in its own branch's
checkout (tools/layout.py finds them). Run from main's checkout:

    py -X utf8 tools/check_all.py                      # everything, all six jars
    py -X utf8 tools/check_all.py --version 1.21.1     # one (the keys of VERSIONS below)
    py -X utf8 tools/check_all.py --part server        # only the server checks (parts: scenes, without, server)

A run PASSes when it finishes, StockFrame logs no error, no class is missing, and exactly the expected optional mods
loaded (so "-PnoAe2" really ran without AE2). Errors from other mods' own assets, and Minecraft skipping data a test
world kept from a mod that is now absent, are known noise (NOISE below). Any other error line makes the run CHECK:
read it before trusting the run. Close any dev client first: the scenes open the same test world.
"""
import argparse
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

import layout

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "check"
# The Gradle daemon runs on JDK 21 (the toolchains are separate: see the root gradle.properties).
GRADLE_JDK = r"C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"

INTEGRATIONS = {  # -P flag that removes the mod -> the line StockFrame logs when the mod is present
    "noAe2": "AE2 found",
    "noRs": "Refined Storage found",
    "noMek": "Mekanism found",
    "noArs": "Ars Nouveau found",
    "noGt": "GregTech CEu found",
    "noEnergy": "Team Reborn Energy found",
}
# Per jar: its Minecraft version and loader folder, the scenes, the boots without optional mods, which integrations it has (their -P flag must
# be absent from the log exactly when the flag is given) and whether GuideME exists there (then the guide book is also
# checked WITHOUT it). 1.20.1-forge (v0.0.35+): the Forge 1.20.1 port; its integrations come in a later step.
VERSIONS = {
    "26.1.2": {
        "mc": "26.1.2",
        "loader": "neoforge",
        "integrations": ["noAe2", "noRs"],
        "guideme": True,
        "scenes": ["m2", "m3", "m4", "a", "b", "c", "d", "e", "g1", "g2", "g3", "g4", "h1", "i1", "j1", "j2", "k1", "t1"],
        "without": [["noAe2"], ["noRs"], ["noAe2", "noRs"]],
    },
    "1.21.1": {
        "mc": "1.21.1",
        "loader": "neoforge",
        "integrations": ["noAe2", "noRs", "noMek", "noArs"],
        "guideme": True,
        "scenes": ["m2", "m3", "m4", "a", "b", "c", "d", "e", "f3", "f4", "g1", "g2", "g3", "g4", "h1", "i1", "j1", "j2", "k1", "t1"],
        "without": [["noAe2"], ["noRs"], ["noMek"], ["noArs"], ["noAe2", "noRs", "noMek", "noArs"]],
    },
    "1.20.1-forge": {
        "mc": "1.20.1",
        "loader": "forge",
        "integrations": ["noAe2", "noGt", "noMek", "noArs"],
        "guideme": True,
        "scenes": ["m2", "m3", "m4", "a", "b", "d", "e", "f3", "f4", "g1", "g2", "g3", "g4", "g5", "h1", "i1", "j1", "j2", "k1", "t1"],
        "without": [["noAe2"], ["noGt"], ["noMek"], ["noArs"], ["noAe2", "noGt", "noMek", "noArs"]],
    },
    "1.20.1-fabric": {
        "mc": "1.20.1",
        "loader": "fabric",
        # AE2 Fabric bundles Team Reborn Energy, so "no energy" is only booted together with "no AE2".
        "integrations": ["noAe2", "noEnergy"],
        "guideme": False,
        "scenes": ["m2", "m3", "m4", "a", "b", "d", "e", "g1", "g2", "g3", "g4", "h1", "i1", "j1", "j2", "k1", "t1"],
        "without": [["noAe2", "noEnergy"]],
    },
    "1.21.1-fabric": {
        "mc": "1.21.1",
        "loader": "fabric",
        # Fabric 1.21.1 has Refined Storage and Team Reborn Energy (no AE2, Mekanism, Ars Nouveau or GuideME release).
        "integrations": ["noRs", "noEnergy"],
        "guideme": False,
        "scenes": ["m2", "m3", "m4", "a", "c", "d", "e", "g1", "g2", "g3", "g4", "h1", "i1", "j1", "j2", "k1", "t1"],
        "without": [["noRs", "noEnergy"]],
    },
    "26.1.2-fabric": {
        "mc": "26.1.2",
        "loader": "fabric",
        # Fabric 26.1.2 has Refined Storage and Team Reborn Energy (no AE2, GuideME, Mekanism or Ars Nouveau release).
        "integrations": ["noRs", "noEnergy"],
        "guideme": False,
        "scenes": ["m2", "m3", "m4", "a", "c", "d", "e", "g1", "g2", "g3", "g4", "h1", "i1", "j1", "j2", "k1", "t1"],
        "without": [["noRs", "noEnergy"]],
    },
}
# Other mods' own asset problems, and Minecraft skipping data a test world kept from a mod that is now absent.
# The CableBusBlock line: AE2 26.1 beta's own cable model, "Recursive update" while loading, seen in 1 of 11 runs (F5).
# Forge 1.20.1: a mixin WARN while GregTech loads (its optional ModernFix integration; ModernFix is not in dev), and
# "unidentified mapping(s)", Forge's wording for a test world's leftovers from a mod absent this run.
# Keep patterns NARROW: a broad "Unable to bake model" would also hide a broken StockFrame model.
NOISE = re.compile(
    r"titanium|GeckoLib|realms|telemetry|narrator|missing model for variant|Unable to load model"
    r"|Unable to bake model: 'CableBusBlock"
    r"|AttachmentHolder|Tried to load invalid item|unrecognized recipe|Ignoring unknown attribute"
    r"|Error loading class: org/embeddedt/modernfix/|unidentified mapping"
    # Fabric dev runs: Loom's offline dev account fails Mojang's auth check (and its stack trace lines); 26.1 words it
    # "Failed to fetch user properties".
    r"|Failed to verify authentication|Failed to fetch user properties|InvalidCredentialsException"
    r"|MinecraftClientHttpException|Status: 401",
    re.IGNORECASE)
OURS = re.compile(r"stockframe|NoClassDefFound|ClassNotFoundException", re.IGNORECASE)
TIMEOUT = 400


def gradle(mc, task, flags):
    """Runs a Gradle task in Minecraft version mc's checkout."""
    env = dict(os.environ)
    if Path(GRADLE_JDK).exists():
        env["JAVA_HOME"] = GRADLE_JDK
    checkout = layout.checkout(mc)
    wrapper = checkout / ("gradlew.bat" if os.name == "nt" else "gradlew")
    cmd = [str(wrapper), task, "--console=plain"] + [f"-P{flag}" for flag in flags]
    try:
        done = subprocess.run(cmd, cwd=checkout, env=env, capture_output=True, text=True, timeout=TIMEOUT)
        return done.returncode, done.stdout + done.stderr
    except subprocess.TimeoutExpired:
        return -1, f"TIMEOUT after {TIMEOUT}s"


def one_run(version, name, task, flags, run_dir, server=False):
    plan = VERSIONS[version]
    folder = layout.checkout(plan["mc"]) / plan["loader"]
    log = folder / ("run-server" if server else "run") / "logs" / "latest.log"
    shots_dir = folder / "run" / "screenshots"
    log.unlink(missing_ok=True)
    started = time.time()
    code, gradle_out = gradle(plan["mc"], task, flags)
    target = OUT / version / name
    target.mkdir(parents=True, exist_ok=True)
    (target / "gradle.txt").write_text(gradle_out, encoding="utf-8")
    text = log.read_text(encoding="utf-8", errors="replace") if log.exists() else ""
    (target / "latest.log").write_text(text, encoding="utf-8")
    shots = []
    if not server and shots_dir.exists():
        for png in sorted(shots_dir.glob("*.png")):
            if png.stat().st_mtime >= started:
                shutil.copy2(png, target / png.name)
                shots.append(png.name)

    errors = [line for line in text.splitlines() if ("ERROR" in line or "Exception" in line) and not NOISE.search(line)]
    ours = [line for line in errors if OURS.search(line)]
    # Scenes that check things log "[devshot] <scene> FAIL ..." (scene i1, v0.0.25): any such line fails the run.
    ours += [line for line in text.splitlines() if "[devshot]" in line and " FAIL " in line]
    others = [line for line in errors if not OURS.search(line)]
    if name == "scene-j2":  # centred note text must really be centred (v0.0.31): measure the shots
        ours += centring_problems(target)
    expected = {f: (f not in flags) for f in VERSIONS[version]["integrations"]}
    wrong_mods = [f"{INTEGRATIONS[f]}={'yes' if (INTEGRATIONS[f] in text) else 'no'}"
                  for f, present in expected.items() if (INTEGRATIONS[f] in text) != present]
    if server:
        finished = "[servercheck] PASS" in text
        detail = next((l.split("]: ", 1)[-1] for l in text.splitlines() if "[servercheck] PASS" in l or "[servercheck] FAIL" in l),
                      "no PASS/FAIL line")
    else:
        finished = "done, closing the client" in text
        detail = f"{len(shots)} shots"
    if not finished or ours or wrong_mods or code != 0:
        status = "FAIL"
    elif others:
        status = "CHECK"
    else:
        status = "PASS"
    problems = ours + [f"wrong integrations: {', '.join(wrong_mods)}"] * bool(wrong_mods) + others[:5]
    if code != 0:
        problems.insert(0, f"gradle exit {code}")
    row = {"version": version, "run": name, "status": status, "detail": detail, "problems": problems,
           "seconds": round(time.time() - started)}
    print(f"{status:5} {version:7} {name:28} {detail}  ({row['seconds']}s)" + ("".join(f"\n        {p[:200]}" for p in problems)), flush=True)
    return row


def centring_problems(folder):
    """Scene j2's shots: letters more than 1.5 pixels off the centre of the text area, as FAIL lines."""
    sys.path.insert(0, str(ROOT / "tools"))
    from measure_centring import offsets
    problems = []
    for png in sorted(folder.glob("j2-*.png")):
        found = offsets(png)
        if found is None or max(abs(found[0]), abs(found[1])) > 1.5:
            problems.append(f"[devshot] j2 FAIL {png.name} off centre {found}")
    if not any(folder.glob("j2-*.png")):
        problems.append("[devshot] j2 FAIL no screenshots")
    return problems


def contact_sheet(version, rows):
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        return None
    tiles = []
    for row in rows:
        for png in sorted((OUT / version / row["run"]).glob("*.png")):
            tiles.append((f"{row['run']}: {png.stem}", png))
    if not tiles:
        return None
    width, height, label, columns = 384, 216, 16, 5
    sheet = Image.new("RGB", (columns * width, ((len(tiles) + columns - 1) // columns) * (height + label)), (24, 26, 32))
    draw = ImageDraw.Draw(sheet)
    for i, (title, png) in enumerate(tiles):
        x, y = (i % columns) * width, (i // columns) * (height + label)
        with Image.open(png) as image:
            sheet.paste(image.convert("RGB").resize((width, height)), (x, y + label))
        draw.text((x + 4, y + 2), title, fill=(230, 230, 230))
    path = OUT / version / "contact-sheet.png"
    sheet.save(path)
    return path


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--version", choices=["all"] + list(VERSIONS), default="all")
    parser.add_argument("--part", default="scenes,without,server", help="comma list of: scenes, without, server")
    parser.add_argument("--scenes", help="comma list: run only these of each jar's scenes (a quick smoke test)")
    args = parser.parse_args()
    parts = set(args.part.split(","))
    only = set(args.scenes.split(",")) if args.scenes else None
    versions = list(VERSIONS) if args.version == "all" else [args.version]
    rows = []
    for version in versions:
        shutil.rmtree(OUT / version, ignore_errors=True)  # this script's own previous report for this version
        plan = VERSIONS[version]
        version_rows = []
        task = f":{plan['loader']}:runDevshot"
        if "scenes" in parts:
            for scene in [s for s in plan["scenes"] if only is None or s in only]:
                version_rows.append(one_run(version, f"scene-{scene}", task, [f"scene={scene}"], OUT))
        if "scenes" in parts and plan["guideme"]:
            # The guide book WITHOUT GuideME (it comes with AE2 in dev): the built-in reader must open instead.
            version_rows.append(one_run(version, "without-ae2-scene-h1", task, ["scene=h1", "noAe2"], OUT))
        if "without" in parts:
            for flags in plan["without"]:
                version_rows.append(one_run(version, "without-" + "-".join(f[2:] for f in flags) + "-scene-a", task,
                                            ["scene=a"] + flags, OUT))
        if "server" in parts:
            version_rows.append(one_run(version, "dedicated-server", f":{plan['loader']}:runDevserver", [], OUT, server=True))
        sheet = contact_sheet(version, version_rows)
        if sheet:
            print(f"contact sheet: {sheet}", flush=True)
        rows += version_rows

    lines = ["# StockFrame check report", "", "| Version | Run | Result | Detail | Seconds |", "| --- | --- | --- | --- | --- |"]
    lines += [f"| {r['version']} | {r['run']} | {r['status']} | {r['detail']} | {r['seconds']} |" for r in rows]
    for r in rows:
        if r["problems"]:
            lines += ["", f"## {r['version']} {r['run']} ({r['status']})", ""] + [f"- `{p[:300]}`" for p in r["problems"]]
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    counts = {s: sum(r["status"] == s for r in rows) for s in ("PASS", "CHECK", "FAIL")}
    print(f"\n{counts['PASS']} PASS, {counts['CHECK']} CHECK, {counts['FAIL']} FAIL -> {OUT / 'summary.md'}", flush=True)
    return 1 if counts["FAIL"] else 0


if __name__ == "__main__":
    sys.exit(main())
