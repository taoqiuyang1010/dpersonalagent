# Enterprise Admin Console: Visual Theme Requirements

English | [中文](enterprise-admin-visual-theme.zh.md)

This document owns the visual contract for `apps/admin-web`, the Vue 3.5 and Vuetify 4.3 management console. It fixes the design direction, color tokens, type scale, corner radii, line weights, component states, and acceptance checks. [The development plan](enterprise-personal-agent-development-plan.md) references this document; feature code must not introduce a second theme.

## Design direction

The console is an operator tool, so density, scanability, and predictable states outrank decoration. Surfaces stay neutral, one accent color marks action and selection, borders are hairlines, and type emphasis comes from size and ink rather than weight.

- Enterprise and restrained: no marketing hero, illustration, gradient, or decorative animation in operational screens.
- Density first: 40 px table rows and 24 px card padding are the default; a comfortable density is reserved for onboarding.
- One accent: `primary` marks action, selection, and links; semantic colors appear only for state.
- Flat by default: cards use a 0.5 px border instead of a shadow, and elevation is reserved for floating surfaces.

## Color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `primary` | `#3457D5` | `#8AA4FF` | Primary actions, selection, links |
| `secondary` | `#5C6B84` | `#A0A9B7` | Secondary actions, supporting text |
| `background` | `#F5F6F8` | `#0E1116` | Page canvas |
| `surface` | `#FFFFFF` | `#161A21` | Cards, tables, overlays |
| `surface-variant` | `#EDF0F4` | `#1E242D` | Sections, table headers, hover |
| `outline` | `#DCE1E8` | `#2A313C` | 0.5 px separators and borders |
| `on-surface` | `#1A1D23` | `#E7EAF0` | Primary text |
| `on-surface-variant` | `#5F6B7A` | `#A0A9B7` | Secondary text and labels |
| `error` | `#C62828` | `#EF9A9A` | Errors and destructive actions |
| `warning` | `#B26A00` | `#FFCC80` | Warnings |
| `success` | `#2E7D32` | `#A5D6A7` | Success states |
| `info` | `#1565C0` | `#90CAF9` | Informational hints and links |

Text and icons use `on-surface` or `on-surface-variant`, and semantic colors never carry body text. A deployment may override `primary` and the logo through environment variables, but it keeps the semantic pairs and verifies every pair at 4.5:1 for body text and 3:1 for large text and controls in both themes.

## Typography

| Role | Size / line height / weight | Use |
|---|---|---|
| Caption | 12 px / 18 px / 400 | Helper text, timestamps, footnotes |
| Table and detail | 13 px / 20 px / 400 | Table cells, descriptions, form hints |
| Body | 14 px / 22 px / 400 | Paragraphs, dialogs, navigation |
| Section title | 16 px / 24 px / 500 | Card titles, dialog titles |
| Page title | 20 px / 28 px / 500 | Page header |
| KPI | 24 px / 32 px / 500 | Dashboard numbers |
| Mono | 13 px / 20 px / 400 | IDs, keys, code |

Text uses `Inter`, `PingFang SC`, `Microsoft YaHei`, `system-ui`, and `sans-serif`; code uses `JetBrains Mono`, `Cascadia Code`, and `ui-monospace`. Font weight never exceeds 500, headings are separated from body text by size and ink, and numeric columns use tabular figures.

## Corner radii and sharp edges

| Radius | Value | Use |
|---|---|---|
| R0 | 0 | Flush edges, adjoining table cells, split controls |
| R4 | 4 px | Inline code, keycaps, small badges |
| R8 | 8 px | Compact icon buttons, tags, compact menu items |
| R12 | 12 px | Buttons, inputs, selects, navigation rows, standard menu items |
| R16 | 16 px | Menu and popover outer, code blocks |
| R20 | 20 px | Content cards, settings cards |
| R28 | 28 px | Dialogs, main panels |

R0 is the only sharp corner: it is used for edges flush with an enclosing surface, adjoining table cells, and split controls, never for a standalone button or card. Intermediate values such as 10 px, 14 px, or 18 px are not introduced. Rounded surfaces use circular arcs by default, and browsers that support `corner-shape` may apply superellipse(1.5); avatars and status dots stay at 50%, and pill chips pair 999 px with `corner-shape: round`.

## Line weights and elevation

| Element | Width | Use |
|---|---|---|
| Neutral hairline | 0.5 px | Card border, dividers, table row lines, chart grid |
| State border | 1 px | Error, warning, and success borders; dashed affordances |
| Focus ring | 2 px, 2 px offset | Keyboard focus on every interactive element |

- A neutral 0.5 px hairline is the only passive border; 1 px is reserved for state-colored and dashed borders, so state never reads as a passive divider.
- Elevated surfaces use the theme shadow, whose first layer is the hairline; never draw a second neutral border over it.
- The focus ring is 2 px with a 2 px offset, is never clipped by `overflow: hidden`, and remains visible on every surface color.
- Chart grids, table separators, and section rules all use the same 0.5 px hairline.

## Layout and density

- The app bar is 56 px, the navigation drawer is 240 px and collapses to 64 px, and the content area is capped at 1600 px.
- Spacing follows an 8 px grid with a 4 px half step; page padding is 24 px, with 32 px above 1440 px, and card padding is 24 px.
- Table rows are 40 px, table headers are 44 px, and page toolbars are 56 px.
- Forms are capped at 720 px, dialogs at 560 px for standard forms and 720 px for tables or previews.
- The supported viewport starts at 1024 px; 1024–1279 px collapses the drawer, and below 1024 px shows a read-only notice instead of a broken layout.
- Numeric columns are right-aligned with tabular figures, and dates use one formatter so tables and charts show the same time zone.

## Component requirements

### Buttons and inputs

- Button heights are 28 px small, 36 px medium, and 44 px large, all at R12; labels are sentence case with no letter spacing.
- Primary actions are filled, secondary actions outlined, tertiary actions text-only, and destructive actions filled with the error color.
- Disabled controls keep their geometry and reduce opacity to 40% while keeping text readable; a disabled control with a reason also carries a tooltip.
- Inputs are 40 px tall with a 0.5 px border, a 13 px label, 12 px help text, and 12 px error text with an icon.
- Icon buttons are square at 36 px or 40 px and always expose a tooltip and an `aria-label`.

### Tables

- Rows are 40 px, headers 44 px and 13 px at weight 500, cells 13 px, and numbers right-aligned.
- Pagination is server-side with 20, 50, or 100 rows and a visible total count.
- Hover uses `surface-variant`, selection uses an 8% primary overlay, and zebra striping is not used.
- Loading shows skeleton rows, an empty result explains why with a primary action, and a failed query keeps the table and shows an in-place retry.
- Columns keep minimum widths; wide tables scroll horizontally inside their container, and the identifier column stays sticky.
- Row actions collapse into an overflow menu when more than three actions exist.

### Cards and dialogs

- Cards use R20, a 0.5 px neutral border, no shadow, and 24 px padding; titles are 16 px at weight 500 and descriptions 13 px.
- Dialogs are 560 px wide by default and 720 px for tables or previews, use R28, and draw a 40% black backdrop without blur.
- Dialog titles are 16 px, body text 14 px, and actions sit at the bottom right in secondary-then-primary order.
- A destructive confirmation names the object and the action, and never relies on a generic "OK" button.
- Dialogs trap focus, return focus to the trigger on close, and close on Escape unless a request is in flight.

### Menus, chips, and tabs

- Menus use R16 outer, 4 px padding, 36 px items at R12, and 20 px icons.
- Chips are 24 px tall at R8 with 12 px text; status chips pair a semantic tint with a dot, so color is not the only signal.
- Tabs use a 2 px primary underline; segmented controls use R12 outer and R8 segments.
- Tooltips use 12 px text, appear after 300 ms, and never contain actions.

### Feedback and states

- Toasts appear bottom-right for at most 4 seconds, one at a time; errors that need action stay in place instead of disappearing.
- Form validation runs on blur and on submit, shows the first error next to its field, and keeps the user's input.
- Table and card loading uses skeletons; page-level initial load uses one centered spinner.
- Empty states name the missing object and offer the primary next action.
- Disabled or blocked actions explain the reason through a tooltip or an inline notice, not through a silent click.

### Charts

- ECharts consumes a theme generated from the color tokens with a six-color, colorblind-safe series palette.
- Grid lines, axes, and separators use 0.5 px; labels use 12 px; tooltips use the surface material.
- Charts have explicit loading, empty, and error states, and never animate on every data refresh.
- KPI cards show a 24 px number, a 12 px label, and a semantic delta with an arrow and text, not color alone.

## Motion

- Transitions run at 150–200 ms with an ease-out curve; hover transitions run at 100 ms.
- Dialogs fade and scale from 0.98 to 1; tables and charts do not slide or bounce.
- `prefers-reduced-motion` removes non-essential transitions, including chart animation.

## Accessibility

- Body text meets WCAG 2.1 AA at 4.5:1, and large text and controls meet 3:1 in both themes.
- Every interactive element is reachable by keyboard, with a visible 2 px focus ring.
- Dialogs and menus trap focus, close on Escape, and restore focus to their trigger.
- Form fields have labels, errors use `aria-describedby`, and tables have captions and scope attributes.
- Layout remains usable at 200% zoom without horizontal scrolling of the page itself.

## Implementation

- `src/plugins/vuetify.ts` defines the light and dark themes once; feature components consume CSS variables and Vuetify theme keys.
- Radius, hairline, and typography values map to CSS variables; a component never hardcodes a hex value or a pixel radius.
- Vuetify defaults for buttons, inputs, cards, tables, and dialogs are set once in the plugin configuration, not per page.
- The ECharts theme is a module built from the same tokens, so a palette change updates charts without touching chart code.
- Brand name, logo, and primary color come from `VITE_BRAND_*` environment variables with neutral defaults.

## Acceptance checklist

- Screenshots exist at 1280 px and 1920 px in both themes for models, users, monitoring, and login.
- Contrast passes for text, icons, focus rings, disabled states, and status chips.
- The whole console is operable with the keyboard alone, including tables, dialogs, menus, and pagination.
- Tables verify loading, empty, error, 1000-row, and narrow-column states without layout shift.
- Charts render in both themes with the token palette and no gradient or 3D effect.
- No page scrolls horizontally at 1280 px, and 200% zoom remains usable.

## Prohibited

- A second global theme, per-page theme overrides, or a component library other than Vuetify.
- Intermediate radii such as 10 px, 14 px, 18 px, or 24 px for ordinary controls and cards.
- Gradients, 3D charts, neon accents, heavy shadows, or decorative looping animation.
- Text below 12 px, font weight above 500, uppercase button labels, or color as the only state signal.
