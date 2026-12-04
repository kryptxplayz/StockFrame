"""StockFrame wiki: turns the in-game StockFrame Guide into GitHub wiki pages.

The guide (common/src/main/resources/assets/stockframe/guides/stockframe/stockframe_guide/*.md) is the ONE source.
This script never adds facts of its own beyond a few wiki-only wording swaps (WIKI_SWAPS), so the wiki can only say
what the game's guide says: a generated mirror, never a hand-edited wiki.

    py -X utf8 tools/make_wiki.py              # writes build/wiki/ for the latest release tag's version number
    py -X utf8 tools/make_wiki.py --version 1.1.0

What it does to each page:
  - the frontmatter title names the page ("Monitor Linker" -> Monitor-Linker.md); index.md becomes Home.md
  - the page's own "# Title" line is dropped (the wiki shows the page name as its title)
  - links to other pages ("monitor-linker.md") become wiki links ("Monitor-Linker")
  - <RecipeFor id="..."/> becomes the recipe, read from every version's recipe files (all six jars must agree;
    tools/layout.py finds each Minecraft version's checkout)
  - <BlockImage>, <ItemImage> and <Row> are dropped: the pages already say everything in words
It also writes _Sidebar.md (every page in guide order, plus links) and _Footer.md, then checks the result: no GuideME
tags or .md links left, every link resolves, no em or en dashes. The guide pages must be the same on every Minecraft
version's branch, since the wiki describes them all.

Publishing: clone
https://github.com/kryptxplayz/StockFrame.wiki.git, replace its .md files with build/wiki/*.md, commit, push.
"""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

import layout

ROOT = layout.ROOT
GUIDE_PATH = "common/src/main/resources/assets/stockframe/guides/stockframe/stockframe_guide"
GUIDE = ROOT / GUIDE_PATH
LANG = layout.shipped("26.1.2", "neoforge", "assets/stockframe/lang/en_us.json")
VERSIONS = layout.loaders()  # (Minecraft version, loader) for all six jars
REPO = "https://github.com/kryptxplayz/StockFrame"

# Names for the vanilla items and common tags the recipes use. A recipe with anything else stops the script, so a new
# ingredient gets a proper name here instead of a raw id on the wiki.
INGREDIENT_NAMES = {
    "#c:ingots/iron": "Iron Ingot",
    "#c:glass_panes": "Glass Pane",
    "#c:dusts/redstone": "Redstone Dust",
    "minecraft:redstone_torch": "Redstone Torch",
    "minecraft:book": "Book",
    "minecraft:paper": "Paper",
}

# Wiki-only wording: the guide is read inside the book, the wiki is not. Each swap must match exactly once, so a guide
# edit that changes these sentences stops the script instead of leaving "this book" on the wiki.
WIKI_SWAPS = {
    "index.md": [
        ("[StockFrame Guide](guide-book.md): this book.",
         "[StockFrame Guide](guide-book.md): the in-game book with these pages."),
    ],
    "guide-book.md": [
        ("The book you are reading. Right-click it to open this guide.",
         "The in-game book with these pages. Right-click it to open the guide."),
    ],
}

HOME_NOTE = ("These pages cover every version of StockFrame: NeoForge, Forge and Fabric, on Minecraft 26.1.2, 1.21.1 "
             "and 1.20.1. Where something only works on some versions, the page says so.")

SIDEBAR_LINKS = [
    ("Download on CurseForge", "https://www.curseforge.com/minecraft/mc-mods/stockframe"),
    ("Roadmap: what's planned", f"{REPO}/blob/main/ROADMAP.md"),
    ("Report a bug or suggest an idea", f"{REPO}/issues"),
    ("Source code", REPO),
]


def fail(message):
    sys.exit(f"make_wiki: {message}")


def guide_pages(paths):
    """file name -> contents, line endings ignored (git checks text out with CRLF on Windows)."""
    return {p.name: p.read_bytes().replace(b"\r\n", b"\n") for p in paths}


def latest_release():
    """The newest release tag's version number ("v1.0.1" -> "1.0.1")."""
    tag = subprocess.run(["git", "describe", "--tags", "--abbrev=0"], cwd=ROOT, capture_output=True, text=True,
                         check=True).stdout.strip()
    return tag.removeprefix("v")


def read_page(path):
    """(title, position, body) of one guide page. The frontmatter holds navigation.title and navigation.position."""
    text = path.read_text(encoding="utf-8").replace("\r\n", "\n")
    match = re.match(r"---\n(.*?)\n---\n", text, re.S)
    if not match:
        fail(f"{path.name}: no frontmatter")
    front, body = match.group(1), text[match.end():]
    title = re.search(r"^\s+title:\s*(.+)$", front, re.M)
    position = re.search(r"^\s+position:\s*(\d+)$", front, re.M)
    if not title or not position:
        fail(f"{path.name}: frontmatter needs navigation title and position")
    return title.group(1).strip(), int(position.group(1)), body


def wiki_name(page_id, title):
    return "Home" if page_id == "index" else title.replace(" ", "-")


# Older tag names for the same items: Forge 1.20.1 uses forge:, Fabric 1.20.1 the old Fabric convention names.
TAG_ALIASES = {
    "#c:iron_ingots": "#c:ingots/iron",
    "#c:redstone_dusts": "#c:dusts/redstone",
}


def normalise(ingredient):
    """One recipe ingredient as "#c:tag" or "namespace:item", whatever the version's JSON style."""
    if isinstance(ingredient, dict):
        ingredient = "#" + ingredient["tag"] if "tag" in ingredient else ingredient["item"]
    ingredient = ingredient.replace("#forge:", "#c:")
    return TAG_ALIASES.get(ingredient, ingredient)


def load_recipe(version, recipe_id):
    """(shape, result id, count) where shape is ("shaped", rows of ingredient-or-None) or ("shapeless", list).
    version is (Minecraft version, loader); 26.1 keeps recipes in data/<ns>/recipe/, older versions in recipes/."""
    mc, loader = version
    path = next((p for p in (layout.shipped(mc, loader, f"data/stockframe/{folder}/{recipe_id}.json")
                             for folder in ("recipe", "recipes")) if p.exists()), None)
    if path is None:
        fail(f"{mc} {loader}: no recipe file for {recipe_id}")
    data = json.loads(path.read_text(encoding="utf-8"))
    result = data["result"]
    result_id, count = result.get("id") or result.get("item"), result.get("count", 1)
    if data["type"] == "minecraft:crafting_shaped":
        key = {k: normalise(v) for k, v in data["key"].items()}
        rows = [[key[c] if c != " " else None for c in row] for row in data["pattern"]]
        return ("shaped", rows), result_id, count
    if data["type"] == "minecraft:crafting_shapeless":
        return ("shapeless", [normalise(i) for i in data["ingredients"]]), result_id, count
    fail(f"{path}: unsupported recipe type {data['type']}")


def recipe_markdown(recipe_id, names):
    recipes = {v: load_recipe(v, recipe_id) for v in VERSIONS}
    first = recipes[VERSIONS[0]]
    for version, recipe in recipes.items():
        if recipe != first:
            fail(f"recipe {recipe_id} differs in {' '.join(version)}: the wiki shows one recipe for every version")
    (kind, parts), result_id, count = first

    def name(ingredient):
        if ingredient in INGREDIENT_NAMES:
            return INGREDIENT_NAMES[ingredient]
        if ingredient.startswith("stockframe:") and ingredient in names:
            return names[ingredient]
        fail(f"recipe {recipe_id}: no name for ingredient {ingredient} (add it to INGREDIENT_NAMES)")

    head = f"**{names[result_id]}**" + (f" (makes {count})" if count > 1 else "")
    if kind == "shapeless":
        items = [name(i) for i in parts]
        listed = items[0] if len(items) == 1 else ", ".join(items[:-1]) + " and " + items[-1]
        return f"{head}: {listed}, anywhere in the crafting grid."
    width = max(len(row) for row in parts)
    lines = [f"{head}:", "", "| " + " | ".join([" "] * width) + " |", "|" + " --- |" * width]
    for row in parts:
        lines.append("| " + " | ".join(name(i) if i else " " for i in row) + " |")
    return "\n".join(lines)


def item_names():
    lang = json.loads(LANG.read_text(encoding="utf-8"))
    names = {}
    for key, value in lang.items():
        parts = key.split(".")
        if len(parts) == 3 and parts[0] in ("block", "item") and parts[1] == "stockframe":
            names[f"stockframe:{parts[2]}"] = value
    return names


def convert(page_id, body, pages, names):
    for old, new in WIKI_SWAPS.get(f"{page_id}.md", []):
        if body.count(old) != 1:
            fail(f"{page_id}.md: wiki swap text not found exactly once: {old!r}")
        body = body.replace(old, new)
    body = re.sub(r"\A\s*# .*\n", "", body, count=1)
    body = re.sub(r"^[ \t]*</?Row>[ \t]*\n", "", body, flags=re.M)
    body = re.sub(r"^[ \t]*<(BlockImage|ItemImage)\b[^>]*/>[ \t]*\n", "", body, flags=re.M)
    body = re.sub(r'<RecipeFor id="([a-z_]+)"\s*/>', lambda m: recipe_markdown(m.group(1), names), body)

    def link(m):
        target, anchor = m.group(2), m.group(3) or ""
        if target not in pages:
            fail(f"{page_id}.md: link to unknown page {target}.md")
        return f"]({pages[target]}{anchor})"

    body = re.sub(r"\]\(([^)]*?/)?([a-z0-9-]+)\.md(#[^)]*)?\)", link, body)
    body = re.sub(r"\n{3,}", "\n\n", body).strip() + "\n"
    if page_id == "index":
        body = HOME_NOTE + "\n\n" + body
    return body


def check(out, pages):
    names = set(pages.values())
    for path in sorted(out.glob("*.md")):
        text = path.read_text(encoding="utf-8")
        if re.search(r"<[A-Z][A-Za-z]+", text):
            fail(f"{path.name}: a GuideME tag is left")
        if re.search(r"\]\((?!https?://)[^)]*\.md[)#]", text):  # a full URL (the roadmap) is fine
            fail(f"{path.name}: a .md link is left")
        for target in re.findall(r"\]\(([A-Za-z0-9-]+)(?:#[^)]*)?\)", text):
            if target not in names:
                fail(f"{path.name}: link to missing wiki page {target}")
        if re.search("[–—]", text):
            fail(f"{path.name}: em or en dash (public text uses none)")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--version", help="StockFrame version for the footer (default: latest release tag)")
    parser.add_argument("--out", type=Path, default=ROOT / "build" / "wiki")
    args = parser.parse_args()
    version = args.version or latest_release()

    sources = sorted(GUIDE.glob("*.md"))
    for mc in layout.VERSIONS:  # one guide for every version: each branch must ship the same pages
        other = layout.checkout(mc) / GUIDE_PATH
        if other != GUIDE and guide_pages(other.glob("*.md")) != guide_pages(sources):
            fail(f"the guide pages on the {mc} branch differ from main's: the wiki describes every version")
    parsed = {p.stem: read_page(p) for p in sources}
    pages = {pid: wiki_name(pid, title) for pid, (title, _, _) in parsed.items()}
    if "index" not in pages:
        fail("the guide has no index.md")
    names = item_names()

    args.out.mkdir(parents=True, exist_ok=True)
    for old in args.out.glob("*.md"):
        old.unlink()
    for pid, (_, _, body) in parsed.items():
        (args.out / f"{pages[pid]}.md").write_text(convert(pid, body, pages, names), encoding="utf-8", newline="\n")

    order = sorted((pos, pid) for pid, (_, pos, _) in parsed.items())
    sidebar = ["**StockFrame Guide**", ""]
    sidebar += [f"* [{parsed[pid][0] if pid != 'index' else 'Home'}]({pages[pid]})" for _, pid in order]
    sidebar += ["", "**Links**", ""] + [f"* [{text}]({url})" for text, url in SIDEBAR_LINKS]
    (args.out / "_Sidebar.md").write_text("\n".join(sidebar) + "\n", encoding="utf-8", newline="\n")
    footer = (f"Generated from StockFrame's in-game guide; describes StockFrame {version}. Like the rest of StockFrame, "
              f"the guide is written with Claude's help. Spotted a mistake? [Report it on GitHub]({REPO}/issues).")
    (args.out / "_Footer.md").write_text(footer + "\n", encoding="utf-8", newline="\n")

    check(args.out, pages)
    print(f"make_wiki: {len(parsed)} pages + sidebar + footer for StockFrame {version} -> {args.out}")


if __name__ == "__main__":
    main()
