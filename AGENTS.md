# Bridge2Phone UI Design Guidelines (`editorial-clay-ui`)

All UI work across **Android (`android-app/`)** and **PC Web Control Panel (`pc-plugin/web-ui/`)** MUST follow the `editorial-clay-ui` skill (`C:\Users\15625\.gemini\config\skills\editorial-clay-ui\SKILL.md`).

## Mandatory Reference Loading
- **Android / Jetpack Compose (`android-app/`)**: Read `C:\Users\15625\.gemini\config\skills\editorial-clay-ui\references\mobile-compose.md` before editing any theme, component, icon, or screen.
- **PC Web Panel & Sidecar (`pc-plugin/web-ui/`)**: Read `C:\Users\15625\.gemini\config\skills\editorial-clay-ui\references\web-desktop-css.md` before editing HTML/CSS/UI.

## Core Design Guardrails
1. **Warm Stone / Parchment Neutrals**: Zero pure black (`#000000`) and zero cold blue-grays (`Slate`/`Zinc`). In Dark Mode, `codeBg` (`#111110`) MUST remain darker than `bg` (`#141413`) so code blocks feel recessed.
2. **5% Terracotta Rule**: At most **ONE** solid `clay` primary CTA per viewport or card. Secondary, cancel, deny, pass, and always-allow actions use neutral `surface` + `border` (reserve `red` text only for irreversible destructive confirmation).
3. **Tri-Family Typography**:
   - **Editorial Serif** (`Source Serif 4` / `Noto Serif SC` on Web; `FontFamily.Serif` on Mobile): Hero headers, empty-state greetings, modal/sheet titles, and H1/H2 headings. Weight locked to `400` or `500` — **NEVER `700 Bold`**.
   - **Humanist Sans** (`Figtree` / `PingFang SC` on Web; `FontFamily.Default` on Mobile): Prose, controls, list titles, and uppercase `SectionEyebrow` labels.
   - **Technical Mono** (`JetBrains Mono` on Web; `FontFamily.Monospace` on Mobile, `tabular-nums`): Mandatory for `IP:Port`, pairing codes, model/effort/context stats, token counts, file paths, tool summaries, inline code (`codeBg` + `clayPill`), and code/diff blocks.
4. **De-boxing & Surfaces**:
   - Unselected list, sidebar, host, device, and directory rows have **NO** border or background fill; apply `surface` fill only to the active/selected item.
   - Assistant replies render full-width directly on `bg` without a chat bubble; only user messages sit in right-aligned `surface` bubbles (`18/18/6/18dp`).
   - Tables have zero vertical gridlines (uppercase eyebrow header + `1px/1dp` horizontal `divider` lines).
   - Mobile uses `0` elevation + `1dp` hairline borders; Web uses `--ring-shadow`.
5. **1.5dp Linear Icons & Quiet Motion**:
   - Do NOT depend on `material-icons-extended`. Use `1.5dp` stroke-only `VectorDrawable` XMLs (`24dp` viewport, no solid fills).
   - Use high-damping, zero-overshoot motion (`dampingRatio >= 0.88f` on Compose; `cubic-bezier(0.2, 0, 0, 1)` `150–200ms` on Web).
6. **Protocol & Logic Isolation**: UI refinements MUST NOT alter REST/WebSocket protocols (`protocol/`), server behavior (`pc-plugin/server/`), or ViewModel/network contracts (`BridgeViewModel.kt`, `core/network/`).

## 6-Point Self-Audit Checklist Before Delivery
1. Are all neutrals warm stone/parchment and is `codeBg` darker than `bg` in Dark Mode?
2. Is there at most ONE solid `clay` CTA per viewport/card, with neutral secondary/deny buttons?
3. Are hero headers `Serif` (`400/500`), prose `Sans`, and all paths/tokens/numbers `Mono`?
4. Are unselected list rows borderless and assistant messages bubble-less?
5. Do icons use `1.5–1.75px/dp` strokes and surfaces avoid heavy drop shadows?
6. Is motion high-damping (`>= 0.88` / `150–200ms`) and corner nesting outer-larger-than-inner?

## Verification Commands
- **PC Server & Web Panel Tests**: `npm --prefix pc-plugin/server test`
- **Android Debug Build**: `gradle -p android-app :app:assembleDebug --no-daemon`
