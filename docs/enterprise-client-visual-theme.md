# Enterprise Client: Visual Theme Requirements

English | [中文](enterprise-client-visual-theme.zh.md)

This document owns the visual requirements for enterprise additions to the DEEPERSONAL client, including the Web and desktop shells. The DEEPERSONAL `ui-theme` package still owns global tokens and light/dark behavior; this document constrains the login, session, model, telemetry, and policy surfaces that the enterprise bundle adds, so those additions look and behave like part of the product.

## Design direction

The client keeps the DEEPERSONAL visual language. Enterprise additions are quiet, task-focused, and consistent with the surrounding conversation UI; they add trust and identity without turning the product into a branded portal.

- Inherit, do not fork: product surfaces consume `--dsw-alias-*` semantic tokens and the existing typography, radius, and elevation.
- Brand only in defined chrome: login, titlebar badge, about, and account menu; conversation and tool surfaces stay product-owned.
- Calm authentication: one primary action, no marketing imagery, and no decorative motion.
- The same state language as DEEPERSONAL: loading, empty, error, offline, and disabled states are explicit and recoverable.

## Theme inheritance

Enterprise feature code follows [the Web style reference](web-styling.md) and [the radius standard](ui-radius.md). Feature CSS uses CSS Modules and `clsx`, consumes semantic aliases, and adds no component library or Tailwind.

- Use `--dsw-alias-*` tokens; literal colors, static palette references, and local theme branches are rejected in review.
- Do not add a second global stylesheet or theme. Enterprise-only values use the `--enterprise-*` prefix and are scoped to enterprise chrome; they never replace a `--dsw-*` token.
- Light and dark follow the DEEPERSONAL preference; every enterprise surface is verified in both themes.
- Reuse `ui-primitives` before writing a control; a new official icon follows the repository artwork rules.
- Typography roles, the 0.5 px hairline, elevation materials, and motion come from the theme; enterprise code does not redefine them.

## Typography, radius, and line weights

| Property | Value | Use |
|---|---|---|
| Row and detail | 13 px / 20 px / 400 | Session rows, model rows, status text |
| Body | 14 px / 22 px / 400 | Login copy, dialog body, banners |
| Section title | 16 px / 24 px / 500 | Login product name, settings sections |
| Page title | 20 px / 28 px / 500 | Full-page enterprise surfaces |
| R4 | 4 px | Inline code, small badges |
| R8 | 8 px | Compact buttons, tags, menu items |
| R12 | 12 px | Standard buttons, inputs, navigation rows |
| R16 | 16 px | Menus, code blocks, grouped content |
| R20 | 20 px | Settings cards, login card |
| R28 | 28 px | Dialogs and main panels |
| Neutral hairline | 0.5 px | Card borders, dividers, row lines |
| State border | 1 px | Error, warning, and success borders |
| Focus ring | 2 px, 2 px offset | Keyboard focus |

The theme owns the type roles; enterprise code may not introduce a new size or a weight above 500. The login product name may use the 16 px or 20 px role, and the accompanying organization name uses the 13 px detail role. R0 appears only on edges flush with an enclosing surface, never on a standalone enterprise control.

## Brand layer

- The enterprise profile supplies `brandName`, `brandLogoLight`, `brandLogoDark`, and `brandPrimary`; assets ship in the enterprise bundle rather than a remote URL.
- Brand chrome appears on the login screen, the titlebar badge, the about panel, and the account menu footer; it does not replace the conversation canvas, tool cards, or message styling.
- `brandPrimary` may color the login primary action and the brand mark only; DEEPERSONAL semantic tokens keep their contrast-verified values.
- The product may say it is built on DEEPERSONAL, but it does not use Deepersonal names or logos in a way that implies official endorsement.
- The titlebar logo renders at 24 px, the login logo at 32 px or 40 px, and clear space equals half the logo height.
- No brand watermark sits behind conversation content, and no brand color is applied to message bubbles.

## Login screen

- The screen uses `--dsw-alias-bg-base` as a full-window surface with a centered card capped at 420 px, R20, a 0.5 px hairline, and no shadow.
- The card shows the brand lockup, the product name at the section-title role, and the organization name at the detail role in secondary ink.
- The SSO action is the only filled primary button at 36 px and R12, full card width; a device-code option, when enabled, is a text button below it.
- The server host or issuer appears at 12–13 px in secondary ink; the screen never displays tokens, client secrets, or provider keys.
- Loading disables duplicate submission and shows a button spinner plus a skeleton for the organization block.
- Authentication errors appear in place above the action with an actionable message and a retry; offline shows a reconnect notice instead of a generic failure.
- Language and theme controls remain available, and initial focus lands on the primary action.

## Session gate and offline states

- The shell distinguishes authenticating, authenticated, expired, revoked, offline, and server-unreachable states.
- Expired or revoked sessions show a blocking notice with a sign-in action; offline and unreachable states show a non-blocking banner.
- Local history remains readable offline, and drafts are preserved; the composer is disabled with a visible reason instead of silently failing.
- Retry re-checks the session first and only then resubmits the failed action; a reconnect never duplicates a turn.
- Persistent errors stay in place with a retry, and toasts are reserved for transient confirmations.
- The account menu exposes sign-out, and signing out warns when telemetry batches are still queued.

## Model picker

- Models served by the enterprise gateway carry an enterprise badge or tag; the badge uses a neutral surface, not a new accent color.
- Models the user cannot access are visible but disabled with a reason in the item's supporting text, or hidden when the server omits them entirely.
- Capability icons, context window, and a search field follow the existing picker patterns; search matches names and labels as the client search rule requires.
- Loading uses skeleton rows, an empty catalog explains the policy, and a failed refresh keeps the previous list with an in-place retry.
- The picker never shows provider keys, base URLs, or upstream account information.

## Telemetry status

- A status chip in the status bar reports pending, uploaded, failed, or dropped batches.
- The chip pairs a semantic color with text or a dot, so color is not the only signal; it uses the 12 px caption role.
- A tooltip reports the last upload time, pending count, and dropped count, and offers a retry action when uploads fail.
- The surface never shows event payloads, prompts, tool output, or file paths.
- A queue above the configured threshold raises a warning banner that names the pending size and the effect on policy.

## Policy and account

- Quota warnings appear as a banner near the composer, with the limit, current usage, and the reset time.
- A disabled tool or model explains the policy reason in place and links to the administrator contact when the deployment configures one.
- When content capture is enabled, a one-time notice states what is captured and links to the policy; it does not interrupt a turn.
- The account menu shows the avatar at 24 px, the user name, the organization, the role, and the sign-out action.

## Motion and feedback

- Motion uses the DEEPERSONAL duration tokens: 100 ms for hover, 200 ms for standard transitions, and 300 ms for larger surfaces; reduced motion removes non-essential transitions.
- Authentication and policy surfaces do not loop, bounce, or animate attention.
- Feedback follows the DEEPERSONAL surfaces: a toast for transient results, an in-place notice for failures that need action, and skeletons for list loading.

## Accessibility and i18n

- Text meets WCAG 2.1 AA at 4.5:1 and large text and controls at 3:1 in both themes.
- Keyboard focus is visible on every enterprise control, dialogs trap and restore focus, and Escape closes dismissible surfaces.
- Status chips and badges expose accessible names, not color alone.
- All enterprise copy lives in typed locale dictionaries and reaches components through `t`; no hardcoded user-visible string ships.
- Layout remains usable at 200% zoom, and errors name the failed action and the recovery step.

## Verification

- Capture the login, expired, offline, model-picker, telemetry, and policy states in light and dark themes at 1280 px, 1440 px, and 1920 px.
- Verify the card at 420 px with long organization names and localized error text.
- Record keyless session snapshots when a model-picker or telemetry change alters visible product output.
- Walk the login, offline retry, and sign-out paths with the keyboard alone.
- Confirm no layout shift or theme flash occurs while the session state resolves.
- Request product or design review for any new enterprise surface before merge.

## Prohibited

- A second theme, a global stylesheet, a component library, or Tailwind in client feature code.
- Literal colors, static palette values, or enterprise tokens overriding `--dsw-*` semantics.
- Official DeepSeek marks used to imply endorsement, or brand watermarks over conversation content.
- Hiding blocking failures in a toast, or showing event payloads in the telemetry surface.
