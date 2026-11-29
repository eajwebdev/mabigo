# MabiGo Logo Kit

Habal-habal & Pedicab booking app for the Municipality of Mabinay, Negros Oriental.
Developed by EAJ Web Development Services.

## Which file to use

| Use | File |
| --- | --- |
| Documents, letters, reports (white paper) | `svg/mabigo-logo-horizontal.svg` or `png/logos/mabigo-logo-horizontal.png` |
| Document footers, MOA, cover pages (with EAJ credit) | `svg/mabigo-logo-endorsed-eaj.svg` |
| Dark backgrounds, slides, banners | `svg/mabigo-logo-horizontal-dark.svg` (navy background) or `svg/mabigo-logo-horizontal-white.svg` (transparent) |
| Website header / navigation bar | `svg/mabigo-logo-horizontal-notag.svg` (light) or `svg/mabigo-logo-horizontal-white.svg` (dark) |
| Posters, tarpaulins, splash screens | `svg/mabigo-logo-stacked.svg` / `svg/mabigo-logo-stacked-dark.svg` |
| Small icons, nav icons, map markers, buttons | `svg/mabigo-mark-color.svg` (or navy / white / black versions) |
| One-color printing, stamps, engraving | `svg/mabigo-mark-black.svg` |
| Website favicon | `web/favicon.ico` + `web/favicon.svg` |
| iPhone home screen / PWA | `web/apple-touch-icon.png`, `web/icon-192.png`, `web/icon-512.png` |
| Facebook / link previews | `web/og-image-1200x630.png` |
| Android launcher icon | `android/mipmap-*/ic_launcher.png` |
| Android adaptive icon | `android/ic_launcher_foreground-432.png` + background `#0A1235` |
| Google Play Store icon | `android/playstore-icon-512.png` |

Always use SVG when the program supports it (websites, Word, PowerPoint, Canva, Figma): it stays sharp at any size.

## Colors

| Name | Hex | Use |
| --- | --- | --- |
| MabiGo Navy | `#0A1235` | Text "Mabi", dark backgrounds |
| Deep Navy | `#1B2760` | Gradients, secondary dark |
| MabiGo Pink | `#D81B60` | Text "Go", pin, buttons |
| Bright Pink | `#FF3D7F` | Pin gradient highlight |
| Slate | `#64748B` | Tagline, secondary text |
| White | `#FFFFFF` | Backgrounds, "Mabi" on dark |

## Typeface

- Logo: Poppins Bold. The text in every SVG is already converted to outlines, so the font does not need to be installed.
- Tagline: Poppins Medium, uppercase, wide letter spacing.
- Poppins is free (SIL Open Font License) from Google Fonts for use in the app and website.

## Rules

- Minimum size: mark 16 px; horizontal logo 120 px wide.
- Keep clear space around the logo equal to the height of the chevron.
- Do not stretch, rotate, recolor outside the palette, or add shadows.
- On photos, place the logo on a solid navy or white panel.

## Web snippet

```html
<link rel="icon" href="/favicon.ico" sizes="any">
<link rel="icon" href="/favicon.svg" type="image/svg+xml">
<link rel="apple-touch-icon" href="/apple-touch-icon.png">
<meta property="og:image" content="/og-image-1200x630.png">
```
