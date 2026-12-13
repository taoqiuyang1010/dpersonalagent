# Admin console page UI rules

English | [中文](enterprise-admin-page-ui-rules.zh.md)

This page derives the console's list-page UI rules from the personnel management page in `apps/admin-web` (`src/features/users/UserListView.vue`), covering color, type, spacing, radius, page skeleton, status expression, interaction feedback, and responsive behavior. The values live in `src/styles/tokens.css`; the rules apply to new and revised console list pages, and that page's rendered result decides the visual tradeoffs.

## Rule source and scope

The personnel management page composes a page head, tabs, a toolbar, a data table, a drawer, and dialogs, which makes it the console's densest page type. Model management, monitoring, and organization management share the same skeleton, so these rules describe list pages rather than personnel.

- Role: an operations tool where density and scannability outrank decoration, without marketing imagery, illustration, or decorative animation.
- One accent: `--adm-primary` marks primary actions, selection, and links, never decoration.
- Semantic colors express status only and never carry body text; a status always shows its label, so color is not the only signal.
- Neutral colors carry structure and the accent carries action; the two never swap.
- Migration scope: these rules are the writing standard for new pages; existing pages align as they are touched and do not conform before that.

## Color

### Surfaces and text

| Token | Value | Use |
|---|---|---|
| `--adm-bg` | `#f5f7fb` | Page background |
| `--adm-surface` | `#ffffff` | Panel, drawer, dialog |
| `--adm-surface-head` | `#fafbfd` | Table header background |
| `--adm-surface-fill` | `#f2f4f7` | Count badge, neutral tag |
| `--adm-surface-hover` | `#f8fbff` | Table row hover |
| `--adm-text` | `#1f2937` | Primary text, button label |
| `--adm-text-secondary` | `#667085` | Page description, header, secondary info |
| `--adm-text-muted` | `#98a2b3` | Footnote, placeholder, close control |
| `--adm-text-label` | `#475467` | Select value, lower-tier label |
| `--adm-border` | `#e6ebf2` | Panel, toolbar, input, and button stroke |
| `--adm-divider` | `#f1f4f8` | Table row divider |

### Accent

| Token | Value | Use |
|---|---|---|
| `--adm-primary` | `#1677ff` | Primary button, selected tab, initial letter |
| `--adm-primary-strong` | `#175cd3` | Link and tab hover |
| `--adm-primary-deep` | `#0b4fd6` | Deep end of the brand mark gradient |
| `--adm-primary-soft` | `#eef6ff` | Selection fill, initial-letter fill, focus-ring fill |
| `--adm-primary-focus` | `#9cc4ff` | Input focus stroke |

A single screen shows at most two filled primary buttons: the page head's create action and the confirming action of the open layer. Every other action uses an outlined or text button.

### Semantic status

| Token | Value | Use |
|---|---|---|
| `--adm-success` / `--adm-success-soft` | `#067647` / `#ecfdf3` | Active, success |
| `--adm-info` / `--adm-info-soft` | `#175cd3` / `#eef6ff` | Built-in, system role |
| `--adm-warning` / `--adm-warning-soft` | `#b54708` / `#fffaeb` | Suspended, pending |
| `--adm-warning-line` / `--adm-warning-text` | `#fedf89` / `#93370d` | Border and text of a caution notice |
| `--adm-danger` / `--adm-danger-soft` | `#b42318` / `#fef3f2` | Disabled, deleted |
| `--adm-danger-line` / `--adm-danger-surface` | `#fecdca` / `#fffbfa` | Danger zone container |

Take the text color and its background together and never one alone. A destructive button's label uses `--adm-danger-action` (`#f04438`), lighter than the status `--adm-danger`, so it stays readable on a white button.

## Type and weight

| Role | Size / weight | Use |
|---|---|---|
| Page title | 26 px / 650 / tracking -0.2 px | Page head `h1` |
| Drawer title | 20 px / 650 | Drawer `h2` |
| Body | 14 px / 400 | Page description, dialog body |
| Table cell | 13 px / 400 | List data |
| Leading identifier | 13 px / 600 | Member or role name |
| Secondary text | 12 px / 400 | Login, timestamp, footnote, tag |
| Table header | 12 px / 600 | `th` |
| Count | 13 px / 400 | Toolbar and footer statistics |
| Monospace | 12 px / 400 | Role code, ID |

- Weight has four steps only: 400, 500, 600, 650. 650 belongs to page and drawer titles; 600 belongs to the leading identifier and table headers.
- The minimum size is 12 px, so 9–11 px text does not appear.
- Numeric columns use `font-variant-numeric: tabular-nums` so tables and charts align.
- Titles separate by size and weight, not by added tracking; the page title's -0.2 px is the only exception.
- The font stack comes from `--adm-font-sans` (Vuetify's Roboto plus CJK fallbacks) and no page overrides it.

## Spacing and rhythm

| Location | Value |
|---|---|
| Page head to content below | 20 px |
| Title to description | 6 px |
| Tab gap / tabs to toolbar | 26 px / 18 px |
| Toolbar padding / element gap | 14 px 16 px / 12 px |
| Table header padding | 10 px 16 px |
| Table cell padding | 13 px 16 px |
| Gap between row actions | 2 px |
| Drawer head padding | 20 px 24 px 0 |
| Drawer body padding | 20 px 24 px 26 px |
| Danger zone top margin / padding | 20 px / 14 px |
| Footer top margin | 12 px |
| Content inset / maximum width | 24 px / 1600 px |

The toolbar and the data table form one panel: the toolbar takes `10px 10px 0 0` and the panel takes `0 0 10px 10px`, with no divider or gap between them and one `--adm-border` stroke around the outside.

## Radius, strokes and elevation

### Radius

| Token | Value | Use |
|---|---|---|
| `--adm-radius-xs` | 6 px | Small button |
| `--adm-radius-sm` | 7 px | Button, input, select |
| `--adm-radius-md` | 8 px | Initial-letter block, inline notice, nav item |
| `--adm-radius-lg` | 9 px | Danger zone, statistic card |
| `--adm-radius-xl` | 10 px | Toolbar, panel, card, brand mark |
| `--adm-radius-dialog` | 12 px | Dialog card |
| `--adm-radius-pill` | 999 px | Status tag, count badge |

Use only the seven values above and introduce no intermediate value such as 5 px or 11 px. A nested container takes the nearest step from the outer radius minus its padding instead of stacking intermediate values.

### Strokes

- Neutral 1 px `--adm-border`: panel, toolbar, input, button, and tab baseline.
- Row divider 1 px `--adm-divider`: between table rows, never after the last row.
- Status 1 px: `--adm-danger-line` for the danger zone and `--adm-warning-line` for a caution notice.

### Elevation

- Backdrop `rgba(16, 24, 40, .38)` without background blur.
- Drawer `-18px 0 50px rgba(16, 24, 40, .16)`, casting left only.
- Popover `0 18px 50px rgba(16, 24, 40, .18)` for selects and date panels.
- Raised `0 1px 3px rgba(16, 24, 40, .08)` for the selected segment of a segmented control.

Panels and cards use no shadow and state their edge with a 1 px stroke; shadows belong to floating layers.

## Page skeleton

Fixed order: page head, tabs (omitted without categories), toolbar, data table, footer. An empty state replaces the table region and nothing else.

### Page head

- The left side holds the title and one description sentence, which names what the page manages rather than how to operate it.
- The right side holds the action area with the primary action last.
- A refresh button always leads the action area, labeled "↻ Refresh".
- The primary action follows the active tab: "＋ New user" on the people tab and "＋ New role" on the role tab.

### Tabs

- Selection uses a 2 px `--adm-primary` underline, and unselected labels use `--adm-text-secondary`.
- A tab label carries a count badge: `--adm-surface-fill` fill, `--adm-radius-pill`, 12 px, showing the current view's total.
- Tabs switch related entities under one management subject; cross-module navigation belongs to the left navigation drawer.

### Toolbar

- Left to right: search field, filter select, count, flexible gap, search button.
- The search field caps at 340 px width with 31 px left padding for the magnifier placeholder; on focus its stroke becomes `--adm-primary-focus` with a `0 0 0 3px var(--adm-primary-soft)` ring fill.
- Search is a draft: typing updates only the draft, and Enter or the "Search" button commits it and resets the page number to 1.
- A filter change applies immediately and also resets the page number to 1.
- Count copy reads "N members" or "N roles", without parentheses or a colon.

### Data table

- Column order is fixed: leading identifier, business fields, status, row actions; secondary columns such as timestamps go last.
- The leading column uses a 31×31 px, radius-8 initial-letter block holding the name's first character, always `--adm-primary` on `--adm-primary-soft`.
- The identifier is 13 px/600, and its secondary line (login, code) is 12 px `--adm-text-secondary` on its own row.
- The table header is 12 px/600 on `--adm-surface-head` with a `--adm-border` baseline and no wrapping.
- Headers are declared through `<ResizableHead>` with a stable per-table `storage-key`: widths drag, arrow keys nudge, and each table persists its own. A new table never hand-writes `<thead>`; a Vuetify data table uses `#header.<key>` slots with `useColumnWidths`.
- Cells are 13 px with a 1 px `--adm-divider` row divider, and the last row draws none.
- The whole row opens the detail drawer, and the row-action cell carries `@click.stop` so it does not collide with the row click.
- Row hover uses `--adm-surface-hover` over a 120 ms transition.
- Secondary columns hide on narrow screens (`.hide-sm`): creation time and role description.
- An empty value renders as "—", never as an empty string or 0.
- The row-action area aligns right with 2 px between buttons, and reversible actions (disable or enable) differ in color from destructive ones (delete).

### Pagination and footer

- The footer splits left and right: "Page N · M members" on the left, previous and next on the right.
- Previous disables on the first page and next disables when `page * size >= total`, at 45% opacity.
- Twenty rows per page, with pagination performed on the server.

### Empty state

- Center it in the table region with 46 px vertical padding, and state that no object matches.
- An empty state caused by filters keeps the toolbar so the user can return to a condition that has data.

## Drawer and dialog

### Drawer

- It slides in flush right at `min(760px, 100vw - 64px)`, with square left corners, full viewport height, and an independently scrolling body.
- A page that must show a wide table beside the form uses the 980 px variant (`.drawer--wide`), which only the model catalog uses.
- The head holds a 38 px initial-letter block, the title, a subtitle (account · department), and a close control at top right, over a 1 px `--adm-border` baseline.
- The body runs top to bottom: error notice, form fields, save and cancel, danger zone.
- Clicking the backdrop closes it; clicking inside the panel does not.
- The close control is 22 px `--adm-text-muted` and darkens to `--adm-text` on hover.
- The save button stays disabled until required fields are valid and enters loading while the request runs.

### Dialog

- It is 560 px wide with a 12 px radius and a 20 px title.
- Use it for creation or short forms of fewer than four fields; prefer the drawer for more fields or when the list is needed for reference.
- Actions place secondary at the left and primary at the right, with the primary disabled until validation passes.
- Form errors render above the fields as a tonal error notice, never in a self-dismissing snackbar.

The layer stack never exceeds two levels: no dialog opens above a drawer.

## Status and tags

| Status | Label | Tag color |
|---|---|---|
| ACTIVE | Active | `--adm-success` / `--adm-success-soft` |
| SUSPENDED | Suspended | `--adm-warning` / `--adm-warning-soft` |
| DISABLED | Disabled | `--adm-danger` / `--adm-danger-soft` |
| DELETED | Deleted | `--adm-danger` / `--adm-danger-soft` |

- The status enum maps both label and color, produced by one pair of functions, so templates carry no conditional branches.
- Tag capsules use 3 px 8 px padding, 12 px text, `--adm-radius-pill`, and a 4 px right margin.
- Several tags in one cell sit in a row with 4 px between them and never wrap.
- A deleted row keeps only "Restore", and the other actions do not render.

## Interaction feedback

- Success and failure use an in-page notice: bottom center, dismissing after 3000 ms, with the semantic success color for success and the semantic danger color for failure.
- Deleting a user, restoring a user, and deleting a role each require confirmation, and the copy names the object and consequence: "Delete the user "display name (login)"? It can be restored afterwards."
- Reversible immediate actions such as disable and enable skip confirmation, send the request, and report the result.
- The primary button enters loading and disables while the request runs, preventing a double submit.
- A failure keeps what the user typed, shows the error in place, and leaves the drawer or dialog open.
- A deleted row disappears while the notice says it can be restored from the "Deleted" status.
- The danger zone sits at the bottom of the drawer and states the precondition first ("This role still has N members; remove them before deleting"), then disables the button instead of hiding it.

## Responsive behavior

- The breakpoint is 760 px. The page head wraps and its action area takes a full row; the toolbar may wrap; the drawer becomes 100vw; the tab gap narrows from 26 px to 16 px; `.hide-sm` columns hide.
- From 1280 px upward the page never scrolls horizontally, and a wide table scrolls inside its panel.
- Narrow layouts keep every primary action, and no destructive action becomes an icon-only button.

## Accessibility

- Every custom button shows a visible focus ring: 2 px `--adm-primary` offset 2 px outward.
- A clickable row is also keyboard reachable: `tabindex="0"` plus Enter, or an equivalent text button inside the row.
- An icon-only button carries both an `aria-label` and a tooltip.
- Status never relies on color alone and always shows its label.
- Contrast: body text at least 4.5:1, controls and large text at least 3:1.

## Implementation

- Take color, size, radius, spacing, and elevation from `tokens.css` variables, and write no hexadecimal color or pixel radius inside a page.
- List-page component styles live in `styles/base.css`: page head, buttons, tabs, toolbar, panel, table, drawer, empty state, and skeleton rows; pages keep layout and composition only.
- Row actions, skeleton rows, and confirmation come from `components/ActionMenu.vue`, `components/SkeletonRows.vue`, and `composables/useConfirm.ts`, so no page reimplements them.
- `base.css` sets a data table's cell size to 13 px explicitly instead of leaving it inherited.
- Vuetify defaults are set once in `plugins/vuetify.ts`: buttons 7 px, small buttons 6 px, cards 10 px, dialogs 12 px, inputs 7 px.

## Acceptance checklist

- The page head, tabs, toolbar, panel, and footer align left and right at 1280 px and 1920 px with no 1 px drift.
- Search, filter, and pagination each reset the page number once, and the list, count, and footer numbers agree.
- Empty, loading, failure, and disabled states each have a visible expression.
- Every destructive action names its object, and data stays on the page after a failure.
- Below 760 px the drawer takes the full width, and focus returns to the trigger after closing.
- A status tag pairs its text color with its background at 4.5:1 or better, and controls at 3:1 or better.

## Prohibitions

- Hardcoding hexadecimal colors, pixel radii, or font sizes inside a page.
- Adding a second accent, gradient buttons, or decorative shadows.
- Using text smaller than 12 px.
- Expressing status with color alone.
- Carrying form errors in a self-dismissing snackbar.
- Flattening more than three text actions into a row instead of collapsing them into an overflow menu.
- Making a whole row clickable without stopping propagation on its actions.
- Performing a destructive action such as delete without confirmation, or confirming without naming the object.

## Divergence from the visual contract

[Enterprise admin console: visual theme](enterprise-admin-visual-theme.md) remains the repository's visual contract document, yet several of its clauses disagree with how the console actually renders. The table lists each difference; these rules follow the actual rendering.

| Item | Contract document | These rules | Resolution |
|---|---|---|---|
| Accent | `#3457D5` | `#1677ff` | Follow the actual rendering |
| Page title | 20 px / 500 | 26 px / 650 | Follow the actual rendering |
| Weight ceiling | No more than 500 | Title 650, identifier 600, letter block 700 | 600–700 for titles and identifiers only |
| Table row height | 40 px | 13 px padding, about 57 px per row | Follow the actual rendering |
| Radius | 4 / 8 / 12 / 16 / 20 / 28 px | 6 / 7 / 8 / 9 / 10 / 12 / 999 px | Follow the actual rendering |
| Neutral line width | 0.5 px | 1 px | Follow the actual rendering |
| Card | R20 with 24 px padding | R10 with 16 px padding | Follow the actual rendering |
| Dialog radius | 28 px | 12 px | Follow the actual rendering |
| Drawer | Undefined | 760 px on the right, 980 px for wide tables | Added by these rules |
| Tag | 24 px tall, R8 | Capsule at 999 px, 3 px 8 px padding | Follow the actual rendering |
| Notice position | Bottom right, at most 4 s | Bottom center, 3000 ms | Follow the actual rendering |

## What these rules do not cover

The console has not adopted the following items yet; new pages still follow the rules.

- Dark theme: tokens carry light values only and the dark theme in `plugins/vuetify.ts` is not wired, so a dark system still shows the light interface.
- Chart-internal type: the workbench is a dashboard outside these list-page rules, and its axis and group labels remain below 12 px.
- Member table loading: organization management uses a Vuetify data table, which shows a progress bar instead of skeleton rows.
