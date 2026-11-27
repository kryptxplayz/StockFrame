---
navigation:
  title: Server Settings
  position: 110
---

# Server Settings

StockFrame is built to be light on a server:

* A screen reads its storage at most once a second, and only while it is loaded.
* Only the top-left block of a screen reads, however big the screen is.
* Screens linked to the same storage share one reading, so a wall of screens on one network costs about the same as
  one screen.
* Note screens never read anything and do no work on the server.
* A screen only sends an update when something on it changed.

## Settings

The settings are in `stockframe-server.toml` in the world's `serverconfig` folder:

* **linkRange**: how far a screen can be from its storage, in blocks. Default 64, from 4 to 256.
* **refreshTicks**: how often a screen reads its storage, in ticks (20 ticks is one second). Default 20, from 5 to
  200. Higher is lighter on the server.
* **maxScreenSize**: the biggest screen in either direction, in blocks. Default 16, from 1 to 32.
