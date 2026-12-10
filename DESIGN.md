# Design System: FitLog

Design system specification extracted from the FitLog Android (Jetpack Compose / Material 3 Expressive) codebase.

## 1. Visual Theme & Atmosphere

FitLog is a calm, tactile personal strength-training journal and Markdown workout logbook built on **Material 3 Expressive**. Its physical metaphor is a crisp, structured athletic field notebook combined with modern tonal layering rather than noisy fitness dashboards or neon gym tropes. Surfaces rely on subtle tonal elevation (`page` canvas beneath crisp `card` surfaces and recessed `cardInset` wells) with generous breathing room, expressive rounded geometry, and spring-based motion (`MotionScheme.expressive()`). Supports both Light and Dark themes, Material You dynamic color, and four curated tonal presets (`Indigo`, `Teal`, `Rose`, `Amber`), with **Indigo Light** serving as the canonical design baseline.

## 2. Color Palette & Roles

### Primary Foundation (Canonical Indigo Light / Dark)
- **Page Canvas (`#efedf4` light / `#121318` dark)**: Tonal app backdrop (`surfaceContainer` in light, `surface` in dark) that grounds cards without heavy shadows.
- **Note Canvas (`#fbf8ff` light / `#121318` dark)**: Clean paper-like reading and writing surface for Markdown workout diaries (`surface`).
- **Raised Card & Search Surface (`#ffffff`–`#fbf8ff` light / `#29292f` dark)**: Elevated tonal container (`surface` / `surfaceContainerLowest` in light, `surfaceContainerHigh` in dark) for workout entries, calendar modules, and settings groups.
- **Card Inset (`#efedf4` light / `#34343a` dark)**: Recessed secondary surface for nested chips, numeric steppers, and quick-entry keys (`surfaceContainer` in light, `surfaceContainerHighest` in dark).
- **Sheet Surface (`#efedf4` light / `#1b1b21` dark)**: Bottom sheets and modal overlays (`surfaceContainer` in light, `surfaceContainerLow` in dark).

### Accent & Interactive
- **FitLog Indigo (`#525b92` light / `#bbc3ff` dark)**: Primary calls to action, active workout controls, selected dates, and FAB fills (`primary`), paired with `#ffffff` (`onPrimary` light) or `#232c61` (`onPrimary` dark).
- **Periwinkle Container (`#dee0ff` light / `#3a4379` dark)**: Tonal primary badges, active navigation pills, and filled tonal buttons (`primaryContainer`), paired with `#3a4379` (`onPrimaryContainer` light).
- **Slate Secondary (`#5b5d72` light / `#c3c5dd` dark)** & **Secondary Container (`#e0e1f9` light / `#434659` dark)**: Supporting chips, filter pills, and secondary actions.
- **Plum Tertiary (`#77536d` light / `#e6bad7` dark)** & **Tertiary Container (`#ffd7f1` light / `#5d3c55` dark)**: Rest-day markers, AI-extracted insight highlights, and editorial accents.
- **Curated Preset Seeds**: Indigo (`#4155c6`), Teal (`#00696b`), Rose (`#9c4146`), Amber (`#7c5800`).

### Typography & Text Hierarchy
- **Obsidian Ink (`#1b1b21` light / `#e4e1e9` dark)**: Primary headings, exercise names, and body copy (`onSurface`).
- **Slate Variant (`#46464f` light / `#c7c5d0` dark)**: Secondary metadata, set/rep labels, and supporting descriptions (`onSurfaceVariant`).
- **Muted Outline (`#767680` light / `#90909a` dark)**: Borders, inactive icons, and input strokes (`outline`).
- **Subtle Hairline (`#c7c5d0` light / `#46464f` dark)**: `1px` dividers and calendar grid separators (`outlineVariant`).

### Functional States
- **Alert Red (`#ba1a1a` light / `#ffb4ab` dark)** on **Error Container (`#ffdad6` light / `#93000a` dark)**: Error banners, destructive confirmations, and vault permission warnings.

## 3. Typography Rules

- **Google Sans Flex (Headings & Display)**: Variable sans-serif tuned with condensed expressive width (`wdth: 90`) and softened terminals (`ROND: 80`), optical sizing enabled.
  - `heroTitle` (`headlineLargeEmphasized`): `32px/40px`, weight `750` for screen titles and daily dates.
  - `headlineMediumEmphasized` / `headlineSmallEmphasized`: `28px/36px` and `24px/32px`, weight `600`–`700` for Markdown `H1`/`H2` and sentence-scaffold prompts (`36px` line-height).
- **Google Sans Flex (UI & Body)**: Standard width (`wdth: 100`) and crisp terminals (`ROND: 0`).
  - `titleMediumEmphasized`: `16px/24px`, weight `600` for section headers and card titles.
  - `noteBody` (`bodyLarge`): `16px/27px`, weight `400`, `+0.15px` letter-spacing for comfortable Markdown journal reading.
  - `count` & `cardMeta` (`labelMediumEmphasized` / `labelMedium`): `12px/16px`, weight `500`–`600` with **tabular figures (`font-feature-settings: "tnum" 1`)** so weights, reps, set counts, and dates align cleanly in columns.
- **Google Sans Code (Monospace)**: `14px/27px`, weight `400` for inline Markdown syntax, raw workout tokens, and vault file paths.

## 4. Component Stylings

- **Buttons & Action Bars**: Material 3 Expressive pill-shaped `Filled` (`#525b92` fill, `#ffffff` label) and `FilledTonal` (`#dee0ff` fill, `#3a4379` label) buttons with generous `48px`–`56px` height (`MediumContainerHeight`), arranged in `FlowRow` with `8px` gaps.
- **Segmented Lists & Cards**: Material 3 Expressive `SegmentedListItem` groups (`2px`–`4px` inner gap between stacked rows; `16px`–`20px` outer corner radius on first/last items, `4px`–`8px` inner corners), using flat tonal `card` surfaces over the `page` backdrop rather than heavy drop shadows.
- **Today Quick Entry & Sentence Scaffold**: Natural-language workout entry header (`sentenceScaffold` + emphasized `sentenceSlot` pills at `24px/36px`) paired with a custom bottom `ExerciseQuickKeyboard` using recessed `cardInset` numeric/unit keys for rapid one-handed gym logging.
- **Diary Preview & Calendar**: Monthly calendar grid marking workout days and rest days with tonal pills, paired with a clean `noteCanvas` card displaying formatted Markdown headings, set lists, and tabular volume summaries.
- **Inputs & Search**: Pill-shaped tonal search bar (`searchField` surface, no harsh outline) and clean borderless `BasicTextField` slots inside entry cards.

## 5. Layout Principles

- **Viewport & Container**: Mobile-first Android layout (`390x884` mobile canvas baseline), edge-to-edge with status bar and navigation bar insets respected. Content constrains to `max-width: 640px` (`PageMaxWidth`) centered on tablets/foldables, switching margins at the `600px` compact breakpoint.
- **Spacing & Rhythm**: Strict `4px` / `8px` baseline grid.
  - Horizontal page margins: `16px` on compact mobile, `24px` on expanded screens.
  - Section rhythm: `SectionHeader` uses `16px` bottom gap to content (`ContentGap`) and `24px` top gap between groups (`GroupGap`).
  - Feature pages use `32px` header-to-content spacing and `24px` bottom safe padding.
  - Minimum `48x48px` touch targets across all interactive controls.

## 6. Design System Notes for Stitch Generation

- **Atmosphere keywords**: Material 3 Expressive, calm athletic field notebook, tonal surface layering, Indigo Light (`#525b92`) on Page Canvas (`#efedf4`) and Note Canvas (`#fbf8ff`), Google Sans Flex rounded expressive headings, tabular numeric readouts, clean segmented list groups, zero neon gradients or cluttered SaaS dashboards.
- **Canonical colors**: FitLog Indigo (`#525b92`), Periwinkle Container (`#dee0ff`), Page Canvas (`#efedf4`), Note Canvas (`#fbf8ff`), Obsidian Ink (`#1b1b21`), Slate Variant (`#46464f`), Plum Tertiary (`#77536d`), Alert Red (`#ba1a1a`).
- **Component prompts**:
  - Mobile Android screen (`390x884`) with edge-to-edge top bar, bold Google Sans Flex (`750` weight, rounded) date title, and flat white tonal cards over `#efedf4` page canvas.
  - Material 3 Expressive segmented list rows with `20px` outer radius, `4px` inner gaps, tabular-figure weight/rep badges (`60 kg × 8`), and pill-shaped Filled/Tonal action buttons.
  - Sentence-style quick workout logger with emphasized interactive slots (`Bench Press · 60 kg · 3 × 8`) and a clean tonal quick-entry keypad anchored above the bottom bar.
