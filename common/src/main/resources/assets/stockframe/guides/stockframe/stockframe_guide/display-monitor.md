---
navigation:
  title: Display Monitor
  icon: display_monitor
  position: 20
item_ids:
- display_monitor
---

# Display Monitor

<BlockImage id="display_monitor" scale="4" />

The Display Monitor shows what is in the storage it is linked to, as rows of names and amounts. It faces you when you
place it, on any wall.

## What it shows

* Each row is a name and an amount: items as a count, fluids and chemicals in mB, energy in FE with the storage's
  capacity.
* With nothing chosen, it shows everything: energy first, then source, fluids, chemicals and items, each largest first.
* With a list chosen, it shows exactly that list in your order, with your labels. Anything the storage does not have
  yet shows as 0.
* The text sizes itself to the screen. Wide screens use up to 4 columns.
* The face is lit, so it reads just as well at night.

## Messages

* **Not linked**: use a [Monitor Linker](monitor-linker.md) on it.
* **Out of range**: the storage is further away than the link range (64 blocks unless the server changed it).
* **Not loaded**: the storage's chunk is not loaded right now.
* **No storage**: the linked block no longer holds anything a screen can read. Link it again.
* **Empty**: the storage is empty.

## Using it

* Link it with a [Monitor Linker](monitor-linker.md).
* Right-click it with an empty hand to [choose what it shows](choosing-what-shows.md).
* Place more next to it to make it [bigger](big-screens.md).

## Recipe

Iron ingots, glass panes and redstone make 4.

<RecipeFor id="display_monitor" />
