---
navigation:
  title: What Screens Can Read
  position: 70
---

# What Screens Can Read

A screen reads any block that offers your loader's standard storage. Every integration below is optional: StockFrame
works without any of these mods.

## Everyday storage

* **Items** from chests, barrels, drawers and machines. With Functional Storage, link the Storage Controller or a
  Controller Access Point to see every connected drawer.
* **Fluids** from tanks and machines, in mB.
* **Energy** from batteries and machines, in FE, with the storage's capacity. On Fabric this includes tech mods that
  use Team Reborn Energy.

A block that holds several kinds shows all of them on one screen.

Some mods' chests and crates skip the standard storage (Nautec's crates are one). Screens read those too, the same way
a hopper does.

## Applied Energistics 2

On NeoForge 26.1.2 and 1.21.1, Forge 1.20.1 and Fabric 1.20.1.

Link the ME Controller, a drive or an energy cell, and the screen shows the whole network: every item and fluid in it.

A network that reaches into another dimension through a Quantum Network Bridge shows up on screens on both sides: link
a screen to the network's blocks in the dimension it is in. AE2 only keeps the bridge connected while both ends are
loaded.

## Refined Storage

On NeoForge 26.1.2 and 1.21.1, and Fabric 1.21.1 and 26.1.2.

Link the Controller, a storage block or a cable, and the screen shows the whole network, including its stored energy.

## Mekanism

On NeoForge 1.21.1 and Forge 1.20.1.

* Chemical tanks and machines show their chemicals in mB, next to their energy and fluids.
* Link a QIO Dashboard, a QIO Drive Array or any other QIO block, and the screen shows the whole QIO frequency.

## Ars Nouveau

On NeoForge 1.21.1 and Forge 1.20.1.

Source Jars and source machines show their source, with their capacity.

## GregTech CEu

On Forge 1.20.1.

Machines, battery buffers and big multiblocks like the Power Substation show their energy in EU, with their capacity.

## Amounts

* Each kind has its own colour: items, fluids, energy, chemicals and source are easy to tell apart.
* Creative storage that never runs out shows the infinity sign.
