# How 12-Column Grids Work in UI Design

Research question: how do layout grids (margin / column / gutter) actually work, does content have to stay inside the grid, and what edge margins are conventional on a fixed 1920×1080 screen like the IHU689G? Sources are primary/official docs, cited inline.

## Anatomy (consistent across all sources)

| Part | Definition | Source |
|------|-----------|--------|
| Columns | The content rails; components align to them. 12 columns is standard for large screens (divides evenly into ½, ⅓, ¼, ⅙). | Material 2, Fluent 2, Atlassian |
| Gutters | Fixed spaces **between** columns; "Gutters are the spaces between columns. They help separate content." Wider gutters for larger screens. | Material 2 responsive layout grid |
| Margins | Space between the outermost columns and the screen edges; "Margins are the space between content and the left and right edges of the screen." Wider margins are appropriate on larger screens. | Material 2 |

A span of N columns includes the N−1 gutters between those columns; margins stay outside every span (per MDC Web `mdc-layout-grid` span mechanics).

## Does content stay inside the grid?

- **Yes, for content and interactive elements.** Atlassian: *"Don't allow content to overflow into gutters or margins. This breaks visual alignment and makes layouts unpredictable."* Material 2: *"Components, imagery, and text align with the column grid."*
- **Exception 1 — designated regions live outside the grid:** navigation drawers, scrollbars, keyline areas ("Permanent UI regions are regions that can be displayed outside of the responsive grid" — Material 2).
- **Exception 2 — full-bleed backgrounds/media bleed past margins; foreground content does not** (Android TV overscan rules; hero/breakout pattern in Fluent 2 and CSS practice).

## Margin conventions at ~1920px wide

| System | Columns | Margins | Gutters |
|--------|---------|---------|---------|
| Material 2 (1920+ breakpoint) | 12 | **24dp** | 24dp |
| Material 3 (extra-large 1600dp+) | 12 | 24dp | 24dp (cap body width ~840–1040dp) |
| IBM Carbon (Max 1584px) | 16 | 24px | 16px (32px effective) |
| Atlassian (xl 1768px+) | 12 | 32px | 16px (fixed grid caps at 1296px) |
| **Android Automotive OS** (car HMI) | — | **12% of working-space width ≈ 230px per side at 1920** | 8dp alignment grid, keylines 32–168dp |
| **Android TV at 1920×1080** (2× the 960×540 canvas) | 12 × 104px | **~116px sides** (5% overscan), 48–56px top/bottom | 40px |

Key observation: on automotive/TV platforms margins are *much* larger than on desktop web (12% vs 24–32px), because the viewer sits ~70cm+ away and content hugging the bezel reads as broken.

## What this means for Coon (IHU689G, 1920×1080)

**Decision (rev. 2):** the grid overlay uses **24px horizontal / 32px vertical edge padding** and 24px gutters; tracks resolve to an integer **134px**. The first revision used the `lg` 32px token on all four sides (≈132.7px fractional tracks); after visual review of the running prototype the horizontal edge padding was reduced to 24px — 32px read heavy next to the 80px top bar, whose content only has ~10px of vertical breathing room — with two side benefits: integer tracks and the top-bar clock aligning exactly with column 1's left edge. The earlier 60px margin variant (which yields integer 128px tracks) remains **rejected**: it is a bespoke value — violating the design system's "use the scales verbatim, no bespoke values" rule — and it costs ~3% of screen width per side versus the mandated minimum.

1. `references/layout.md` mandates ≥32dp edge padding everywhere and a 12-column grid with 24dp gutters. The prototype's 24px horizontal padding is a deliberate owner override after visual review; at gutter 24 it yields integer 134px tracks (token-only 32px padding produced fractional ≈132.7px tracks). The Android app should treat 24px as the target content padding for consistency.
2. The prototype grid overlay draws only the **safe content area** (inside 24px horizontal / 32px vertical margins, above the 112px dock). Elements measured against it are content elements.
3. Full-bleed content (maps, camera, media artwork — the only full-bleed allowed per the layout doc) is measured against the screen edge (0–1920), not the grid.
4. Automotive platforms run much larger margins (Android Automotive ≈12% ≈ 230px, Android TV ≈116px at 1080p), so even the original 32px was the aggressive-small end by car standards; 24px horizontal is an accepted deviation for this 14.6" unit.

## Sources

- Material Design 2 — Responsive layout grid: https://m2.material.io/design/layout/responsive-layout-grid.html (2018 full text via web.archive.org; breakpoint table mirrored at mdc.almoamen.net/layout/responsive-layout-grid)
- MDC Web implementation (span semantics, defaults): https://github.com/material-components/material-components-web/tree/master/packages/mdc-layout-grid
- Material Design 3 — Grids & spacing: https://m3.material.io/foundations/layout/grids-spacing/grids
- Android Automotive OS — Design for Driving, Layout (12% margins, keylines): https://developers.google.com/cars/design/automotive-os/design-system/layout
- Android Auto — Layout: https://developers.google.com/cars/design/android-auto/design-system/layout
- Android TV — Layouts (overscan, 12×52dp grid): https://developer.android.com/design/ui/tv/guides/styles/layouts
- Apple HIG — Layout (safe areas, full-screen backgrounds extend under bars; no numeric margins outside tvOS): https://developer.apple.com/design/human-interface-guidelines/layout
- IBM Carbon — 2x Grid: https://www.carbondesignsystem.com/elements/2x-grid/overview/
- Atlassian Design — Grid (overflow rule): https://atlassian.design/foundations/grid
- Microsoft Fluent 2 — Layout: https://fluent2.microsoft.design/layout
