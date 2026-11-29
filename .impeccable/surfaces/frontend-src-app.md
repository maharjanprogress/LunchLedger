---
version: 1
slug: "frontend-src-app"
primary_target: "frontend/src/app"
related_targets: []
---

# LunchLedger app shell (all signed-in screens + auth)

Scope: the whole Angular app (frontend/src/app): auth, dashboard, lunches, lunch entry, colleagues, restaurants & menus, payments, friends, my tabs, reports. Visitor mode: Operate.

Audience/job: the person who fronts lunch for colleagues records who ate what (phone, at the table) and collects repayments and reviews balances (laptop, office). Secondary: a linked friend reads their own tabs.

Constraints: Angular 18 + Material 18 standard controls; NPR amounts exact to the paisa; friendly casual copy; light theme primary with a dark theme.

## Direction contract

THESIS: Every colleague has a page in your khata, and paid lunches get crossed off. Refuses the category default of a white fintech dashboard of same-size metric cards with one green accent.

OWN-WORLD: Red bookcloth (#9E1B32) shell rail; cool ruled-paper white ground; blue ballpoint ink (#1D3C8F) for every figure; a pale red margin rule inside ledger lists; settled green and pending amber only as state. Mukta, three sizes, tabular figures. Standard Material inputs, buttons, tabs, tables.

STORY: The user sees instantly who owes how much and what's unpaid, records a lunch by tapping items per person, records a payment, and watches the oldest lunches get crossed off.

FIRST VIEWPORT: Desktop: red rail left (brand, nav with counts, "Record lunch" action at its foot). Main: a sentence heading "People owe you Rs. X across N unpaid lunches", a compact ruled strip of today/week/month, then the "Who owes you" ledger page (avatar, name, context, blue amount right-aligned, status) beside today's lunch and a 7-day chart. Phone: top bar + bottom nav, ledger first.

FORM: Hisab Khata, position 6 of 7 on the grounded list (assigned by the roll). seed:2fd1d45603b237bf. Signature move: the chukta strike, a ballpoint diagonal drawn across a settled row with a small CHUKTA stamp, animated once when a payment settles it.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Raises: tabular figures in one column rhythm (Exposure Record); one identity colour per colleague everywhere (Transit Diagram); three-size type scale (Acetate Manual); each status said once per row (Catalog Sleeve).
