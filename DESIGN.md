---
name: LunchLedger
description: "A lunch khata: who ate what, who owes what, crossed off when paid."
colors:
  ballpoint: "#1D3C8F"
  ballpoint-soft: "#E9EDFA"
  cloth: "#9E1B32"
  cloth-deep: "#84142A"
  cloth-ink: "#FFFFFF"
  cloth-ink-2: "#F6D3D9"
  margin-rule: "#EBB3BC"
  ground: "#F3F4F7"
  paper: "#FFFFFF"
  paper-2: "#F8F9FB"
  rule: "#DCE0E8"
  rule-soft: "#ECEEF3"
  ink: "#1B2233"
  ink-2: "#4A5470"
  ink-3: "#65708A"
  ok: "#1E7A4C"
  ok-bg: "#E5F3EB"
  warn: "#8A5A00"
  warn-bg: "#FBF0D9"
  partial: "#1D3C8F"
  partial-bg: "#E9EDFA"
  danger: "#B42318"
  danger-bg: "#FDECEA"
  series-others: "#2A4DB0"
  series-me: "#B8641A"
  identity-rust: "#B4461B"
  identity-teal: "#0E6F86"
  identity-violet: "#6B3FB8"
  identity-green: "#16774A"
  identity-ochre: "#9A5B05"
  identity-rose: "#B0306A"
  identity-cornflower: "#3E5BB0"
  identity-olive: "#5F6B12"
  identity-brick: "#8A3B2B"
  identity-pine: "#0D6E64"
typography:
  display:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "40px"
    fontWeight: 700
    lineHeight: 1.1
    letterSpacing: "-0.02em"
  headline:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "26px"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "-0.01em"
  title:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: 1.5
  body:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 400
    lineHeight: 1.5
  label:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.5
  figure:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: 1.5
    fontFeature: "\"tnum\" 1"
  micro:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 500
    lineHeight: 1.5
    fontFeature: "\"tnum\" 1"
  stamp:
    fontFamily: "Mukta, system-ui, sans-serif"
    fontSize: "11px"
    fontWeight: 700
    lineHeight: "18px"
    letterSpacing: "0.08em"
rounded:
  hairline: "4px"
  sm: "8px"
  md: "10px"
  lg: "12px"
  dialog: "16px"
  pill: "999px"
  round: "50%"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "20px"
  page-y: "28px"
  page-x: "36px"
  page-x-phone: "14px"
components:
  button-primary:
    backgroundColor: "{colors.ballpoint}"
    textColor: "{colors.paper}"
    typography: "{typography.title}"
    rounded: "{rounded.pill}"
    height: "40px"
    padding: "0 24px"
  button-outlined:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ballpoint}"
    typography: "{typography.title}"
    rounded: "{rounded.pill}"
    height: "40px"
    padding: "0 24px"
  button-record:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.cloth}"
    typography: "{typography.title}"
    rounded: "{rounded.md}"
    height: "48px"
  button-danger:
    backgroundColor: "{colors.danger}"
    textColor: "{colors.paper}"
    rounded: "{rounded.pill}"
    height: "40px"
  rail:
    backgroundColor: "{colors.cloth}"
    textColor: "{colors.cloth-ink}"
    width: "248px"
    padding: "20px 14px 14px"
  nav-link:
    textColor: "{colors.cloth-ink-2}"
    rounded: "{rounded.sm}"
    padding: "9px 12px"
  nav-link-active:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.cloth}"
    rounded: "{rounded.sm}"
    padding: "9px 12px"
  fab:
    backgroundColor: "{colors.cloth}"
    textColor: "{colors.cloth-ink}"
    rounded: "{rounded.round}"
    size: "56px"
  sheet:
    backgroundColor: "{colors.paper}"
    rounded: "{rounded.lg}"
  sheet-head:
    typography: "{typography.title}"
    padding: "14px 20px"
    height: "56px"
  ruled-row:
    padding: "12px 20px 12px 16px"
    height: "60px"
  figures-strip-value:
    textColor: "{colors.ballpoint}"
    typography: "{typography.figure}"
    padding: "12px 18px"
  avatar:
    textColor: "{colors.paper}"
    rounded: "{rounded.round}"
    size: "32px"
  person-chip:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink-2}"
    rounded: "{rounded.pill}"
    height: "36px"
    padding: "0 10px 0 6px"
  person-chip-on:
    backgroundColor: "{colors.ballpoint-soft}"
    textColor: "{colors.ink}"
    rounded: "{rounded.pill}"
    height: "36px"
  menu-tile:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    padding: "10px 12px"
    height: "60px"
  input-plain:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sm}"
    height: "40px"
    padding: "0 12px"
  status-unpaid:
    textColor: "{colors.warn}"
    typography: "{typography.label}"
  status-partial:
    textColor: "{colors.partial}"
    typography: "{typography.label}"
  status-paid:
    textColor: "{colors.ok}"
    typography: "{typography.label}"
  settled-row:
    textColor: "{colors.ink-3}"
  menu-item-hidden:
    textColor: "{colors.ink-3}"
  chukta-stamp:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ok}"
    typography: "{typography.stamp}"
    rounded: "{rounded.hairline}"
    padding: "0 6px"
  error-note:
    backgroundColor: "{colors.danger-bg}"
    textColor: "{colors.danger}"
    typography: "{typography.label}"
    rounded: "{rounded.md}"
    padding: "10px 12px"
  tooltip:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    rounded: "{rounded.md}"
    padding: "10px 12px"
---

# Design System: LunchLedger

## Overview

**Creative North Star: "The Hisab Khata"**

LunchLedger is a shopkeeper's account book for lunch. The app is bound in red bookcloth: a sticky rail on desktop, a red top bar on the phone, a red cover on the sign-in screen. Inside the binding everything is ruled paper. Every colleague has a page, each lunch is a line written in blue ballpoint, and when a person's repayments reach a lunch, that line gets crossed off with a ballpoint diagonal and a small green CHUKTA ("settled") stamp. All of the visual system follows from that one picture. Cloth is the cover, paper is where the work happens, and ballpoint is the only ink figures are written in.

The density is set by a working ledger, not a marketing dashboard. Summary totals run as one ruled strip between two hairlines, not as a row of metric cards. Lists are ruled pages with a pale red margin line past the avatar column, 60px rows, and figures right-aligned in tabular columns. The type is Mukta at three sizes, and weight does most of the hierarchy work. Colour is kept for meaning. Blue means money or an action, cloth red means the binding, and green, amber and red are used only for status, always with an icon and a word.

The system explicitly rejects the category default: a white fintech dashboard of same-size metric cards with a single green accent. Controls are standard Angular Material 18 (Material 3), themed with the ballpoint palette and Mukta. The table-side lunch editor is the exception. It uses bespoke chips, menu tiles and plain inputs so a whole lunch can be recorded quickly on a phone.

**Key Characteristics:**
- Red bookcloth shell (rail, top bar, FAB, auth cover, the landing page's front and back covers) around cool ruled-paper sheets.
- Every money figure in blue ballpoint, semibold, tabular, two decimals, never wrapped.
- Ruled ledger lists with a 1.5px pale red margin rule and soft row hairlines.
- The chukta strike: a ballpoint diagonal across every settled row, in grey ink, with a CHUKTA stamp wherever the row has room. It is drawn once, when a payment settles the row.
- Three text sizes (14 / 16 / 26px). Weight and colour carry the hierarchy.
- Flat paper. Shadows appear only on things that float or are active.
- One identity hue per colleague, on their avatar disc. "Me" always wears ballpoint.
- A full dark theme (class `html.dark`) that keeps the same roles: dark cloth, near-black paper, lighter ballpoint.

## Colors

The palette is an account book: bookcloth red on the outside, cool white paper, blue-black ink for words, blue ballpoint for numbers, and three quiet state colours.

### Primary
- **Ballpoint Blue** (#1D3C8F): Every money figure (`.amt`, strip values, row amounts, line totals), links, the caret, text selection, the focus ring, the chukta stroke, and the Material primary (filled buttons, toggles, form-field focus). Material's primary palette is generated from this ink: tone 40 in light mode, and tone 80 (equal to the dark `--ballpoint`) in dark mode, so each theme has a single pen blue. It is the colour of anything written in pen.
- **Ballpoint Wash** (#E9EDFA): The selected state of a person chip, and the background of the "part paid" status.

### Secondary
- **Bookcloth Red** (#9E1B32): The binding. Used for the desktop rail, the phone top bar, the phone FAB, the sign-in cover, the landing page's front and back covers, the `theme-color` meta, and the active bottom-nav item. Pages and sheets never use it.
- **Deep Bookcloth** (#84142A): The darker turn of the cloth.
- **Cloth Ink** (#FFFFFF) and **Faded Cloth Ink** (#F6D3D9): Text on the cloth. Full white for the brand, active items and counts. The faded pink for idle nav labels, the username and the auth lede. In light mode the active rail item is a white chip with cloth-red text.

### Tertiary
- **Margin Red** (#EBB3BC): The 1.5px vertical margin rule inside ruled ledger sheets. It is decoration with a job: it separates the avatar gutter from the writing column, as the margin line does in a paper khata.

### Neutral
- **Desk Ground** (#F3F4F7): The page background behind sheets and the auth form side.
- **Paper** (#FFFFFF): Sheets, dialogs, the bottom bar, the save bar, tooltips, chips and tiles.
- **Paper Shade** (#F8F9FB): Row hover and the item-picker well in the lunch editor.
- **Rule** (#DCE0E8): Sheet borders, sheet-head dividers, strip hairlines, input strokes.
- **Soft Rule** (#ECEEF3): Row separators inside sheets, chart gridlines, strip column dividers.
- **Ink** (#1B2233): Body text and names.
- **Ink Second** (#4A5470): Secondary lines, dates, `dt` labels, chart ticks, idle bottom-nav labels.
- **Ink Third** (#65708A): Tertiary hints, empty-state icons, settled ("done") row text, idle icons.

### State (always paired with an icon and a word)
- **Settled Green** (#1E7A4C on #E5F3EB): Paid, Settled, All settled, the CHUKTA stamp border and text, payment lines ("− Rs. 500.00"), completed setup steps.
- **Pending Amber** (#8A5A00 on #FBF0D9): Unpaid, Owes you.
- **Partial** (#1D3C8F on #E9EDFA): Part paid and In credit. This is deliberately the same ink as ballpoint, so a partly paid line still reads as "money in pen".
- **Danger** (#B42318 on #FDECEA): Errors and destructive confirmations only.

### Chart Series
- **Colleagues** (#2A4DB0) and **Me / Turmeric** (#B8641A): The two stacked series in the spending bar chart. In dark mode they become #6F8CE8 and #C98340. Both pairs were checked with a palette validator against #FFFFFF and #1A1D24.

### Identity Hues
Ten hues, assigned by `id % 10`: Rust (#B4461B), Teal (#0E6F86), Violet (#6B3FB8), Green (#16774A), Ochre (#9A5B05), Rose (#B0306A), Cornflower (#3E5BB0), Olive (#5F6B12), Brick (#8A3B2B) and Pine (#0D6E64). Each was chosen so that white initials on it reach at least 4.5:1. They fill the avatar disc behind the initials and nothing else. The "Me" entry always uses ballpoint.

### Named Rules
**The Ballpoint Rule.** Every money figure is written in ballpoint: blue, weight 600, tabular figures, `white-space: nowrap`, "Rs." with two decimals. Blue is never used decoratively. If something is blue, it is a figure, a link, focus, or the primary action.

**The Bookcloth Rule.** Cloth red belongs to the binding only: rail, top bar, FAB, bottom-nav active mark, auth cover, landing covers. A sheet, row or figure inside the paper never turns red.

**The Said-Once Rule.** A status appears once per row, as a coloured icon plus a word (`ll-status`). Green, amber and danger red are never used as fills, borders or accents for anything other than state. Settled is said by the chukta strike itself. A paid ledger row drops its status word because the stamp says it. On dense list rows (dashboard Today, Recent lunches, the lunches list) and on narrow settled dashboard rows, the strike and grey ink carry "settled" without a stamp, and screen readers still hear "Settled". The strike is never used to mean anything else.

## Typography

**Display Font:** Mukta (self-hosted, weights 400 / 500 / 600 / 700, latin and latin-ext subsets, with system-ui fallback)
**Body Font:** Mukta (same stack)
**Icon Font:** Material Symbols Outlined (outlined at rest, `FILL 1` on active nav items)

**Character:** Mukta is a Devanagari-rooted humanist sans. It feels at home with Nepali names and "Namaste", stays plain enough for exact figures, and has the tabular numerals the ledger depends on. A single family at a few sizes keeps the book quiet, so the figures stand out.

### Hierarchy
- **Display** (700, 40px, 1.1, −0.02em): Cover headlines only (sign-in cover and landing front cover), max 14ch. Steps down to 28px under 900px.
- **Headline** (700, 26px, 1.2, −0.01em): Page titles and the dashboard's sentence heading ("People owe you Rs. 4,250.50"), auth form titles, and the save-bar total.
- **Title** (600, 16px, 1.5): Sheet headings, names in rows, entry titles, buttons.
- **Body** (400, 16px, 1.5): Running text and inputs.
- **Figure** (600, 16px, tabular): Money in ballpoint, in rows, strips and totals. Inside a headline, a figure takes the headline's size.
- **Label** (400–500, 14px, 1.5): Secondary row lines, dates, strip `dt`s, status words, hints, legends.
- **Micro** (500, 12px, tabular): Data-ink annotations only: chart ticks and axis labels, bottom-nav labels, quantity badges on menu tiles, "custom" tags, captions. Never prose.
- **Stamp** (700, 11px, 0.08em, uppercase): The CHUKTA stamp, and nothing else.

### Named Rules
**The Three Sizes Rule.** App pages use 14, 16 and 26px (`--t-sm`, `--t-md`, `--t-lg`). Use weight and ink colour for any further hierarchy. The 12px micro size is only for annotating data or chrome. The 40px display size exists only on the covers (sign-in and landing).

**The Tabular Column Rule.** Every figure uses tabular numerals and is right-aligned in its own column, so paisa line up down the page. Dates use tabular numerals too.

**The Stamp Lettering Rule.** Uppercase, tracked lettering belongs to the CHUKTA stamp. Headings, labels and buttons stay in sentence case (Material's button letter-spacing is reset to 0).

## Layout

The desktop shell is a two-column grid: a 248px sticky cloth rail (full viewport height, scrolls on its own) and a fluid content column. Pages sit in a centred `.page` container with a 1280px max width, padded 28px top, 36px sides and 56px bottom. A page opens with a `page-head` row: the headline and a muted sub-line on the left, and actions bottom-aligned on the right, wrapping as needed. Next comes the figures strip, then sheets. On the dashboard the sheets form a 1.45fr / minmax(320px, 1fr) grid of two stacked columns with 20px gaps. The left column holds the "Who owes you" ledger, then the 14-day chart. The right column holds the Today sheet (today's lunch, one line per person, with a bill total under a 1.5px ballpoint rule), then Recent lunches. "Who owes you" also keeps colleagues settled in the last 7 days, as grey struck rows below those who still owe.

Spacing works on a 4px base, mostly in steps of 8, 12, 16 and 20px. Sheet heads are 14px × 20px with a 56px minimum height. Sheet bodies are 16px × 20px. Rows are 12px × 20px with a 60px minimum. Gaps between sheets are 20px. Form grids are two columns with a 16px column gap.

Breakpoints:
- **≤1100px:** the dashboard grid collapses to one column, ordered ledger, Today, Recent, chart. The lunch editor follows at 1080px, and its sticky details panel becomes static.
- **≤900px:** the rail is hidden. A sticky cloth top bar (brand and avatar, safe-area aware) and a fixed five-slot paper bottom bar take over: Home, Lunches, a raised 56px cloth FAB for "Record lunch", People, and More. The editor's save bar docks above the bottom bar.
- **≤760px:** ledger rows reflow into a two-line grid (entry and amount, then date and balance, then status), and column headers are hidden.
- **≤720px:** page padding drops to 16px × 14px (96px bottom, clearing the bottom bar). The strip becomes a two-column grid. On the dashboard the strip is compact instead: today / week / month stay on one row, and the all-time figures move to a second strip at the foot of the page. Form grids go to one column. The margin rule moves to 56px.

### Named Rules
**The Margin Rule.** A ruled ledger sheet carries a 1.5px Margin Red vertical line 64px from its left edge (56px on phones), just past the 32px avatar column. Writing starts after it.

**The Strip-Not-Cards Rule.** Summary totals sit in one `<dl>` strip between two hairline rules. Columns are split by soft vertical rules, labels are 14px Ink Second and values are ballpoint figures. Never present totals as a row of separate same-size cards.

## Elevation & Depth

The system is flat paper. Depth comes from the change in tone between Desk Ground and Paper and from 1px rules, not from shadows. Sheets have a 1px Rule border and no shadow. Shadows appear only on things that float above the page or are being worked on.

### Shadow Vocabulary
- **Lift** (`box-shadow: 0 1px 2px rgba(20, 28, 48, .06), 0 4px 14px rgba(20, 28, 48, .06)`; dark: `0 1px 2px rgba(0, 0, 0, .3), 0 6px 18px rgba(0, 0, 0, .25)`): The `--shadow` token. Used for chart tooltips and the active person card in the lunch editor.
- **Save Bar** (`box-shadow: 0 -6px 18px rgba(20, 28, 48, .06)`): The fixed bottom save bar in the lunch editor, casting upward.
- **Cloth FAB** (`box-shadow: 0 4px 12px rgba(158, 27, 50, .35)`): The phone "Record lunch" button, tinted with cloth.
- **Cover Sample** (`box-shadow: 0 10px 30px rgba(40, 0, 10, .25)`): The example khata page lying on the auth cover and the landing cover.

### Named Rules
**The Flat Paper Rule.** Surfaces are flat at rest. A shadow means "floating" (tooltip, save bar, FAB, the sample page on the cover) or "active" (the person card being edited). Cards never get a resting shadow.

## Shapes

Corners are gently rounded, never sharp and never blobby. Sheets use 12px. Interactive surfaces use 8–10px: nav items and plain inputs 8px, large CTAs (rail "Record lunch", auth submit), menu tiles, search fields, tooltips and error notes 10px. Dialogs use 16px. Material's own buttons keep their M3 pill shape, as do person chips and the month navigator. Avatars and the FAB are circles. The CHUKTA stamp and the focus ring use a 4px hairline radius. Chart bars have 4px rounded tops only at the data end of the stack, with a 2px paper gap between the stacked segments.

Borders are always 1px Rule or Soft Rule. The two exceptions are the 1.5px margin rule and the 1.5px stamp border. The recurring silhouette is a ruled row: a hairline under each line of the page, and a slightly rising ballpoint diagonal (`M0.5 7.2 C 30 6.2, 62 4.4, 99.5 2.6`) across a settled one.

## Components

### Buttons
Tactile and plain: standard Material 3 buttons in ballpoint ink.
- **Shape:** M3 pill (40px tall). Large CTAs are 48px with a 10px radius and 16px / 600 labels.
- **Primary:** filled ballpoint with white label. Used once per view for the main action ("Record lunch", "Record payment" in its dialog, "Save").
- **Outlined:** stroked, ballpoint label, for the secondary action beside it ("Record payment" on the dashboard).
- **Text:** `mat-button` for sheet-head links ("All colleagues", "Reports") and dialog Cancel.
- **Danger:** a confirm dialog with `danger` swaps the filled container to danger red with a white label.
- **Rail Record:** at the foot of the rail, a 48px white button with cloth-red label and a plus icon.
- **Focus:** a global 2px ballpoint outline with a 2px offset. On the cloth rail the outline turns white.

### Chips
- **Person chip** (lunch editor participants): 36px pill, 1px Rule border, Paper fill, 14px / 500 Ink Second label, with a leading icon or avatar. Hover darkens the border to Ink Third. When selected (`aria-pressed`), it takes the Ballpoint Wash fill, a ballpoint border, Ink text and a ballpoint icon. Transitions take 150ms on the shared ease-out.

### Cards / Containers
- **Sheet:** Paper fill, 1px Rule border, 12px radius, no shadow. The head row has a 56px minimum, 14px × 20px padding, a Title-weight `h2` on the left, a text button or count on the right, and a Rule divider below. The body is 16px × 20px.
- **Menu tile** (item picker): 60px minimum, 10px × 12px padding, 10px radius, 1px Rule border. Hover turns the border ballpoint, and pressing scales it to .97. The name is 500 weight and the price is a 14px ballpoint figure. A ballpoint quantity badge (12px / 700, white) sits top-right once the item is picked.
- **Person card** (editor): a sheet that takes a ballpoint border and the Lift shadow while active.

### Inputs / Fields
- **Material fields** (dialogs, auth, filters): default M3 form fields at full width, themed with ballpoint, with Mukta labels and an "Rs." text prefix for amounts. Material button-toggle groups are used for payment method and report period.
- **On-menu toggle** (restaurant menu): a Material slide toggle labelled "On menu". A hidden item greys its name and price to Ink Third, with no strikethrough.
- **Plain inputs** (editor price cells, search): 36–40px tall (46px for the friends search), 1px Rule border, 8–10px radius, Paper fill, inherited font, tabular and right-aligned for prices. Focus replaces the border with a 2px ballpoint outline at −1px offset.
- **Error:** inline error notes use Danger on Danger wash, 10px radius, 10px × 12px padding, with a 20px icon. Field errors use Material's `mat-error`.

### Navigation
- **Rail (desktop):** cloth background, a 20px / 700 brand with a 32px logo ringed in 1.5px white at 50% alpha, and nav links at 9px × 12px with an 8px radius, a 22px outlined icon and a 500 label in Faded Cloth Ink. Hover adds a 10% white wash. The active link is a white chip with cloth-red text, a 600 label and a filled icon. Counts are 20px pills in 22% white (cloth on the active chip) with tabular 13px numerals. The account button sits at the foot on a 14% black wash.
- **Phone:** a sticky cloth top bar, and a fixed paper bottom bar with five slots of 24px icons and 12px / 500 labels. The active slot turns cloth red (Faded Cloth Ink in dark mode) with a filled icon, and the centre slot is the raised cloth FAB. An 8px cloth dot on "More" signals pending requests.

### Ledger (signature)
A colleague's khata page (`ll-ledger`): an ordered list of lunches and payments, newest first, with a running balance. Desktop columns are date 92px, entry (fluid), amount 128px, status 190px and balance 120px, with 16px gaps and 60px rows separated by Soft Rule. Lunch amounts are ballpoint. Payment lines show a green payments icon and a green "− Rs." figure. Balances are Ink Second, and negative (credit) balances use Partial. Under 760px each row becomes a two-line grid.

### Chukta Strike (signature)
The settled mark (`ll-chukta`), placed inside any positioned row. An SVG ballpoint stroke (1.6px, round caps, ballpoint at 55% opacity, non-scaling) runs across the row. It is inset by `--chukta-left` / `--chukta-right`, which each row sets to clear its avatar, date or action columns. When `showStamp` is on, the stroke is joined by the shared CHUKTA stamp (`ll-stamp`), placed `--stamp-right` from the row's end. The stamp is 11px / 700 uppercase with 0.08em tracking, a 1.5px Settled Green border and text, a Paper fill, a 4px radius and a −5° tilt. When a payment settles a row, the stroke draws once (700ms on `cubic-bezier(.16, 1, .3, 1)`, 150ms delay) and the stamp pops in from 1.4× scale (350ms, 750ms delay). Text and figures in a settled (`.done`) row fade to Ink Third. Screen readers get "Settled".

Where it appears:
- **With the stamp:** the colleague ledger, settled colleagues on the dashboard's "Who owes you" (the stamp is hidden under 720px, where the context line wraps), and the example page on the auth and landing covers (`ll-sample-page`; its stamp drops out when the page is under 400px wide, leaving the strike).
- **Stroke only:** dashboard Today, Recent lunches and the lunches list, where Recent keeps its "Settled" status word. Lunch detail also strikes each paid person without the overlay stamp, and instead places a static `ll-stamp` in the status column.

### Status
`ll-status`: a 16px outlined icon and a 14px / 500 word in the state colour, with no fill and no pill. The vocabulary is Unpaid (schedule, amber), Part paid · Rs. X left (timelapse, partial), Paid / Settled / All settled (check_circle, green), In credit (savings, partial) and Yours (person, Ink Second).

### Avatar
A circle (32px in rows, 24–36px in chips and lists, 56px on detail heads) filled with the colleague's identity hue and white 600 initials at 40% of the diameter. A profile photo replaces it when one is present. "Me" shows the word "Me" on ballpoint.

### Bar Chart
Stacked bars: colleagues' share at the bottom and my share (turmeric) on top, with a 2px paper gap between them and a 4px rounded top on the data end. The y-axis has three ticks (0, half, max) on Soft Rule gridlines over a Rule baseline. Ticks and x labels are 12px tabular Ink Second, and the legend uses 10px swatches with a 3px radius. Each bar is a focusable hit target. Its tooltip is a Paper card with the Lift shadow, a 10px radius and tabular figures. Hover brightens the bar by 8%.

### Landing Page
The public front page for signed-out visitors at `/`, built as a closed book. The **front cover** is cloth: the brand and a "Sign in" text link with a "Create account" button on top, then the Display headline, an 18px Faded Cloth Ink lede, a 48px cover button ("Start your lunch ledger") beside an "I already have an account" link, and the example khata page on the right (below the pitch under 900px). The **inside** is the desk ground with a centred 920px column of three sections, each a Headline, an Ink Second sub-line and a sheet: "How it works" is a ruled sheet whose gutter holds 32px numbered circles (1px Rule ring, Ink Second numeral); the features are a two-column sheet (260px Title-weight term, Ink Second description; one column under 720px); the FAQ is a sheet of question-and-answer rows. The **back cover** is cloth again: a closing Headline with a cover button, then a hairline and a 14px footer line with Sign in and Create account links. Cover buttons use the rail-active pair (white with cloth label; pale rose with deep cloth in dark mode), a 10px radius, and a 4px white glow on hover. The page uses no icon font, so its indexed text is exactly its copy.

### Payment QR
`ll-qr-image` shows a payment QR on a white square (always white, also in dark mode, so phones can scan it), with a 1px Rule border and an 8px radius. On Payment settings, QR codes sit in a grid of 180px-minimum cards: the image, then a 600-weight label and Ink Second details that keep their line breaks, with a ⋮ menu for Edit and Delete. A payer's tab shows **Pay with QR** as the filled primary action while they owe, and a quieter outlined **Payment QR** once settled. The dialog shows one QR at a time (a button-toggle group picks between several), sized to `min(300px, 100%, 30vh)` so the remark to copy stays in view on phones. The remark sits in a monospace code box with a Copy button.

### Gmail checks and Needs review
The connection state is said once, as a 20px icon plus a word in the state colour: Checking (green), Connected but not checking, or Checking with problems (amber), and Stopped (danger). Errors use the inline danger note. Facts (Gmail address, reading since, last check, next check) sit in a grid of label-over-value pairs, not cards. Needs review and Recorded from email are ruled sheets whose margin rule starts below the sheet head, like the dashboard ledger. A review row shows its amount in ballpoint, the reason in Ink Second (allowed to wrap), sender, time and subject, then Record payment (outlined), Dismiss (text) and an Open in Gmail icon. Recorded rows show the amount in Settled Green, like payment rows.

### Empty State
Centred, 40px × 24px padding: a 40px Ink Third outlined icon, a Title-weight line in Ink, and one friendly Ink Second sentence ("Every lunch is crossed off. Chukta!"), with an optional action.

## Do's and Don'ts

### Do:
- **Do** write every amount as a ballpoint figure: "Rs." plus two decimals, weight 600, tabular, no wrap, right-aligned in its column.
- **Do** put summary totals in one ruled strip (`<dl>` between two Rule hairlines, soft vertical dividers), and lists on ruled sheets with the Margin Red rule at 64px (56px on phones).
- **Do** cross off every settled row with `ll-chukta` and grey its text to Ink Third. Show the stamp where the row has room, and only the stroke on dense lists. Animate it only at the moment a payment settles it; on later visits it is static.
- **Do** say each status once, as a coloured icon plus a word. Drop the word when the CHUKTA stamp already says it.
- **Do** keep cloth red on the binding (rail, top bar, FAB, bottom-nav active mark, auth cover, landing covers) and paper inside it.
- **Do** keep text to 14 / 16 / 26px and build hierarchy with weight (400 / 500 / 600 / 700) and the three inks.
- **Do** give each colleague their identity hue on their avatar and keep it the same everywhere they appear. "Me" is always ballpoint.
- **Do** define every new colour as a token on `:root` with a matching value under `html.dark`, and honour `prefers-reduced-motion` (all animations collapse to 0.01ms).

### Don't:
- **Don't** build a white fintech dashboard of same-size metric cards with one green accent. That is the category default this system rejects.
- **Don't** use Settled Green, Pending Amber or Danger as decoration, fills or brand accents. They are state colours only and always come with a word.
- **Don't** put cloth red inside a sheet, on a figure or on body text.
- **Don't** round, abbreviate or wrap a money figure. The short "1k / 2k" forms are for chart axis ticks only.
- **Don't** add a resting shadow to a sheet or row. Shadows are for floating or active things.
- **Don't** use identity hues for text, borders or state, and don't add an eleventh hue without checking white initials reach 4.5:1 on it.
- **Don't** set headings, labels or buttons in uppercase tracked lettering. That lettering is reserved for the CHUKTA stamp.
- **Don't** strike through anything that is not settled. Hidden, archived or inactive items grey out to Ink Third instead.
- **Don't** restyle the stamp inline. Use `ll-stamp`.
