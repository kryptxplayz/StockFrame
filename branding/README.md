# StockFrame branding

All Rights Reserved (see [LICENSE-ASSETS](../LICENSE-ASSETS)). Real in-game renders, no image AI.

## In use (Kryptx's picks, 2026-11-26/27)

| What | File | Where it goes |
| --- | --- | --- |
| Logo | [logo-V1/stockframe-logo-V1-c-orange.png](logo-V1/stockframe-logo-V1-c-orange.png) (1024x1024) | CurseForge project logo |
| Banner | [banner-V1/stockframe-banner-V1-a-white.png](banner-V1/stockframe-banner-V1-a-white.png) (1920x480) | Top of the CurseForge description; header of the Discord `#stockframe-info` post |

The other files in each folder are the options he did not pick, kept as the record of that version.

## Remaking them

```bash
gradlew :neoforge-26.1.2:runDevshot -Pscene=logo -PwindowSize=1920x1080   # renders (scene DevLogoScene)
py -X utf8 tools/make_logo.py logo-1-right V2                             # branding/logo-V2/
py -X utf8 tools/make_banner.py V2                                        # branding/banner-V2/ (uses logo-V1's cutout)
```

Never overwrite a version: a change is a new V folder.
