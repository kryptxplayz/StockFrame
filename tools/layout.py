"""Where each Minecraft version's code lives, for the tools that work on every version.

Each Minecraft version has its own git branch with the same layout: common/ (what both loaders share) plus one folder
per loader. main (this checkout) is the newest version; the others are checked out next to it as git worktrees:

    git worktree add ../stock-frame-1.21.1 1.21.1
    git worktree add ../stock-frame-1.20.1 1.20.1

The tools find those checkouts through `git worktree list`, wherever they are.
"""
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Minecraft version -> (branch, its loader folders). The first loader is the NeoForge (or Forge) one.
VERSIONS = {
    "26.1.2": ("main", ("neoforge", "fabric")),
    "1.21.1": ("1.21.1", ("neoforge", "fabric")),
    "1.20.1": ("1.20.1", ("forge", "fabric")),
}
RESOURCES = "src/main/resources"


def worktrees():
    """branch -> the folder it is checked out in."""
    out = subprocess.run(["git", "worktree", "list", "--porcelain"], cwd=ROOT, capture_output=True, text=True,
                         check=True).stdout
    found, path = {}, None
    for line in out.splitlines():
        if line.startswith("worktree "):
            path = Path(line[len("worktree "):])
        elif line.startswith("branch refs/heads/"):
            found[line[len("branch refs/heads/"):]] = path
    return found


def checkout(mc):
    """The folder where Minecraft version mc's branch is checked out (stops with the command to fix it if none)."""
    branch = VERSIONS[mc][0]
    found = worktrees()
    if branch not in found:
        raise SystemExit(f"Minecraft {mc}: branch {branch} is not checked out anywhere. "
                         f"Run: git worktree add ../stock-frame-{mc} {branch}")
    return found[branch]


def loaders():
    """Every (Minecraft version, loader folder) pair, newest version first."""
    return [(mc, loader) for mc, (_, folders) in VERSIONS.items() for loader in folders]


def shipped(mc, loader, rel):
    """The file a loader's jar ships at rel (a path under src/main/resources): the loader's own copy, else common's."""
    base = checkout(mc)
    own = base / loader / RESOURCES / rel
    return own if own.exists() else base / "common" / RESOURCES / rel


def place(mc, files):
    """Write generated resources for one Minecraft version. files: loader -> {path under src/main/resources: bytes}.
    A file every loader gets the same goes to common/; one that differs goes to each loader's folder. The copy in the
    other place is removed, so a jar never ships two copies of one path."""
    base = checkout(mc)
    folders = VERSIONS[mc][1]
    paths = set().union(*(files[loader].keys() for loader in folders))
    written = 0
    for rel in sorted(paths):
        contents = [files[loader].get(rel) for loader in folders]
        if all(c is not None and c == contents[0] for c in contents):
            targets = {base / "common" / RESOURCES / rel: contents[0]}
            stale = [base / loader / RESOURCES / rel for loader in folders]
        else:
            targets = {base / loader / RESOURCES / rel: c for loader, c in zip(folders, contents) if c is not None}
            stale = [base / "common" / RESOURCES / rel]
        # Text is compared with line endings ignored: git checks text out with CRLF on Windows.
        same = (lambda a, b: a == b) if rel.endswith(".png") else \
            (lambda a, b: a.replace(b"\r\n", b"\n") == b.replace(b"\r\n", b"\n"))
        for path, data in targets.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            if not path.exists() or not same(path.read_bytes(), data):
                path.write_bytes(data)
                written += 1
        for path in stale:
            if path.exists():
                path.unlink()
                print(f"  moved: {path.relative_to(base)} (now in {next(iter(targets)).relative_to(base)})")
    return written
