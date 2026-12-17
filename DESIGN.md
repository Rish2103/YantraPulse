---
version: "DESIGN.md Stripe-Inspired v2.0"
name: YantraPulse Design System (Stripe-Inspired)
inspiredBy: "Stripe (https://getdesign.md/stripe/design-md)"
description: "A precision, Stripe-inspired design system for YantraPulse — an on-device DSP and LiteRT machine telemetry & diagnostics app. Built on cool alabaster (#F6F9FC) and pure white (#FFFFFF) surfaces, deep slate ink (#0A2540), crisp 1dp hairline borders (#E3E8EE), Stripe Blurple (#635BFF) reserved strictly for primary CTAs and active states, and mandatory tabular numerals (tnum) across all live frequency, RPM, and health-score readouts."

colors:
  # Brand & Primary Action
  primary: "#635BFF"           # Stripe Blurple — primary CTAs, active tabs, focus indicators ONLY
  primary-pressed: "#4B45C6"   # Pressed state for primary CTAs
  primary-soft: "#F5F4FF"      # Subdued Blurple tint for active chips & selection backgrounds
  primary-border: "#C7C4FF"    # Hairline border for active Blurple-tinted selections

  # Surfaces & Canvas
  canvas: "#F6F9FC"            # Cool Alabaster Canvas — main app background
  surface: "#FFFFFF"           # Pure Surface — cards, sheets, dialogs, input fields
  surface-subdued: "#F1F5F9"   # Subdued Slate — segmented control tracks, secondary pill fills
  surface-hover: "#E2E8F0"     # Subtle pressed/hover surface step

  # Ink & Typography Hierarchy
  ink-primary: "#0A2540"       # Deep Slate Ink — headings, primary metrics, card titles
  ink-secondary: "#425466"     # Muted Slate — body copy, descriptions, placement hints
  ink-muted: "#697386"         # Quiet Slate — metadata, timestamps, axis labels
  on-primary: "#FFFFFF"        # Crisp white text on Blurple or dark surfaces
  on-media: "#FFFFFF"          # High-contrast text over camera preview

  # Hairline Borders & Dividers
  hairline: "#E3E8EE"          # 1dp card strokes, table dividers, chart gridlines
  hairline-strong: "#CBD5E1"   # Focused input borders, secondary button strokes

  # Semantic Status & Telemetry
  emerald-ink: "#0E6245"       # Healthy status text & high-contrast positive badges
  emerald-trace: "#00D4B6"     # Crisp telemetry waveform/spectrum trace (IMU channel)
  emerald-soft: "#ECFDF5"      # Healthy pill background
  amber-ink: "#B45309"         # Warning status text
  amber-signal: "#F59E0B"      # Warning indicator / peak highlight
  amber-soft: "#FFFBEB"        # Warning pill background
  crimson: "#DF1B41"           # Stripe Crimson — fault alerts, stop button, critical status
  crimson-soft: "#FEF2F2"      # Critical pill background
  telemetry-blue: "#0284C7"    # Acoustic channel trace (48kHz FFT)

typography:
  display:
    fontFamily: "SansSerif (Inter / SF Pro / Roboto geometric)"
    fontSize: 28sp
    fontWeight: 600
    lineHeight: 34sp
    letterSpacing: -0.5sp
  heading:
    fontFamily: "SansSerif"
    fontSize: 22sp
    fontWeight: 600
    lineHeight: 28sp
    letterSpacing: -0.3sp
  section-title:
    fontFamily: "SansSerif"
    fontSize: 16sp
    fontWeight: 600
    lineHeight: 22sp
    letterSpacing: -0.15sp
  card-title:
    fontFamily: "SansSerif"
    fontSize: 15sp
    fontWeight: 500
    lineHeight: 20sp
    letterSpacing: 0sp
  body:
    fontFamily: "SansSerif"
    fontSize: 14sp
    fontWeight: 400
    lineHeight: 20sp
    letterSpacing: 0sp
  body-tabular:
    fontFamily: "SansSerif"
    fontSize: 13sp
    fontWeight: 500
    lineHeight: 18sp
    letterSpacing: 0sp
    fontFeature: "tnum"
  button:
    fontFamily: "SansSerif"
    fontSize: 14sp
    fontWeight: 500
    lineHeight: 20sp
    letterSpacing: 0sp
  label:
    fontFamily: "SansSerif"
    fontSize: 12sp
    fontWeight: 500
    lineHeight: 16sp
    letterSpacing: 0.1sp
  micro-tabular:
    fontFamily: "SansSerif"
    fontSize: 11sp
    fontWeight: 400
    lineHeight: 15sp
    letterSpacing: 0.1sp
    fontFeature: "tnum"

rounded:
  xs: 4dp      # Inline status tags, micro badges
  sm: 6dp      # Form inputs, compact filter chips
  md: 8dp      # Segmented controls, secondary buttons, icon tiles
  lg: 12dp     # Standard cards, oscilloscope panels, dialogs
  xl: 16dp     # Hero diagnostic card, modal bottom sheets
  pill: 9999dp # Primary CTAs, status pills

spacing:
  xxs: 4dp     # Base 4dp grid unit
  xs: 8dp      # Tight element gaps, icon-to-label spacing
  sm: 12dp     # Internal component spacing, button row gaps
  md: 16dp     # Standard card padding, screen horizontal gutter
  lg: 20dp     # Hero card padding, section gaps
  xl: 24dp     # Major vertical section separation
  xxl: 32dp    # Top-level breathing room

elevation:
  flat: 0dp        # Default surfaces — separation achieved via 1dp #E3E8EE hairline
  subtle: 1dp      # Optional micro-lift for primary hero card or floating controls
  overlay: 4dp     # Modal dialogs and bottom sheets only

motion:
  press-scale: 0.98f
  spring-damping: "Spring.DampingRatioNoBouncy (1.0)"
  spring-stiffness: "Spring.StiffnessMedium"
  enter-duration: 240ms
  exit-duration: 180ms
  reduced-motion: "Respect Settings.Global.ANIMATOR_DURATION_SCALE == 0f; fall back to 160ms opacity cross-fade."
---

# YantraPulse Design System (Stripe-Inspired)

## 1. Aesthetic Direction & Anti-Slop Principles

YantraPulse adopts **Stripe's engineering precision**: calm alabaster surfaces (`#F6F9FC`), crisp pure-white cards (`#FFFFFF`) bounded by `1dp` hairline strokes (`#E3E8EE`), deep slate typography (`#0A2540`), and disciplined whitespace.

### Strict Rules
- **No decorative gradients or glow blobs:** Never use radial aura washes, neon borders, or hue-to-hue background gradients. Depth comes from surface contrast (`#FFFFFF` on `#F6F9FC`) and `1dp` `#E3E8EE` hairlines.
- **Stripe Blurple (`#635BFF`) is disciplined:** Reserved exclusively for primary CTAs, active segmented/category states, and key interactive links. Never use Blurple as a decorative card background or body-text color.
- **Zero gratuitous pulsing:** No infinite `animate-pulse` / sonar rings on static or progress chrome. Live activity is communicated through real 60fps waveform/FFT telemetry and deterministic progress indicators.
- **No emoji icons or uppercase tracked eyebrows:** Use clean vector line icons (`16dp`–`18dp`) and sentence-case labels everywhere.
- **Mandatory Tabular Numerals (`tnum`):** Every RPM readout, frequency (`Hz`), amplitude (`RMS`, `dB`), health score (`/100`), percentage (`%`), timestamp, and cost (`₹`) must use `fontFeatureSettings = "tnum"` so live telemetry never jitters horizontally.

---

## 2. Color Tokens

| Token | Hex | Role |
| :--- | :--- | :--- |
| `StripeCanvas` | `#F6F9FC` | Main app background (Cool Alabaster) |
| `StripeSurface` | `#FFFFFF` | Cards, panels, dialogs, active segments |
| `StripeSurfaceSubdued` | `#F1F5F9` | Segmented control track, secondary chip fill |
| `StripeInk` | `#0A2540` | Primary headings, titles, key numeric values |
| `StripeInkSecondary` | `#425466` | Body copy, placement instructions, descriptions |
| `StripeInkMuted` | `#697386` | Captions, axis labels, timestamps, metadata |
| `StripeHairline` | `#E3E8EE` | `1dp` card borders, dividers, chart gridlines |
| `StripeHairlineStrong` | `#CBD5E1` | Secondary button strokes, focused input borders |
| `StripeBlurple` | `#635BFF` | Primary CTAs, active states, focus rings |
| `StripeBlurplePressed` | `#4B45C6` | Pressed state for primary CTAs |
| `StripeBlurpleSoft` | `#F5F4FF` | Selected category tile / active chip background |
| `EmeraldHealthy` | `#0E6245` | Healthy status text & badges (AA+ contrast on light) |
| `EmeraldTrace` | `#00D4B6` | Live IMU vibration waveform & FFT trace |
| `AmberWarn` | `#B45309` | Caution status text & badges |
| `AmberSignal` | `#F59E0B` | Peak warning markers & LED blink alerts |
| `CrimsonAlert` | `#DF1B41` | Critical fault status, stop scan CTA, fault trace |
| `TelemetryBlue` | `#0284C7` | Live acoustic 48kHz waveform & FFT bars |

---

## 3. Typography Scale

- **Primary Family:** Geometric Sans-Serif (`FontFamily.SansSerif`), optical sizing via tight negative tracking on display/headings and neutral/slightly-positive tracking on small labels.
- **Weights:** `400` (Regular), `500` (Medium), `600` (SemiBold). Avoid heavy `700`–`900` weights.
- **Tabular Numerals:** Apply `fontFeatureSettings = "tnum"` on all numeric readouts, gauges, and table rows.

---

## 4. Core Components

### `StripeCard`
- **Background:** `StripeSurface` (`#FFFFFF`)
- **Border:** `1.dp` solid `StripeHairline` (`#E3E8EE`)
- **Radius:** `12.dp` (standard), `16.dp` (hero/modal)
- **Elevation:** `0.dp` (flat hairline architecture)

### Primary & Secondary Buttons
- **Primary (`StripePrimaryButton`):** `StripeBlurple` (`#635BFF`) fill, `#FFFFFF` text, `RoundedCornerShape(50)` pill or `8.dp` compact action, `44.dp` minimum touch height.
- **Secondary (`StripeSecondaryButton`):** `StripeSurface` (`#FFFFFF`) fill, `1.dp` `StripeHairlineStrong` (`#CBD5E1`) border, `StripeInk` (`#0A2540`) text.

### Segmented Control
- **Track:** `StripeSurfaceSubdued` (`#F1F5F9`), `8.dp` radius, `3.dp` inner padding.
- **Active Segment:** `StripeSurface` (`#FFFFFF`), `6.dp` radius, `1.dp` `StripeHairline` border, `StripeInk` (`#0A2540`) `500` text.

### Oscilloscope & Drift Charts (`DualSpectrumCanvas`, `OverlaidSpectrumCanvas`, `HistoryDriftScreen`)
- **Container:** `StripeCard` (`12.dp` radius, `1.dp` `StripeHairline` border).
- **Gridlines:** `1.dp` `StripeHairline` (`#E3E8EE`) horizontal rules—no glowing grids.
- **Traces:** Crisp `2.dp`–`2.5.dp` rounded strokes with subtle area fill (`alpha = 0.10f`), zero neon blur.
- **Readouts:** Right-aligned tabular numerals (`tnum`) in `11.sp`–`12.sp`.

---

## 5. Motion & Tactile Feedback

- **Press Feedback (`tactileClick`):** Instant pointer-down scale to `0.98f` using `spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)` paired with hardware haptic confirmation.
- **State Transitions:** Critically damped springs (`DampingRatioNoBouncy`) for panel expansions and tab switches; `fadeIn`/`fadeOut` fallback when `ANIMATOR_DURATION_SCALE == 0f`.
