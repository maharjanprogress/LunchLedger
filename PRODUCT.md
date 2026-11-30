# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users
Office colleagues in Nepal who eat lunch together. The primary user is the person who fronts the bill at the restaurant and later collects from everyone. They use the app in two scenes equally: on a phone at or right after lunch (pick the restaurant, assign each item to who ate it), and on a laptop at the office (record repayments, review balances and reports).

A second audience is the colleague who owes: once linked as a friend, they open a read-only "My tabs" view to see what they owe each person and why.

## Product Purpose
LunchLedger removes the hassle of calculating and remembering shared lunch expenses. It records who ate what, works out each person's share automatically, applies repayments, and shows at a glance who still owes how much. Success: nobody keeps a mental or paper tally, and "how much do I owe you?" has an instant, trusted answer.

## Positioning
Built around the restaurant visit, not a generic split-the-bill: the user keeps each restaurant's menu with prices, then just taps which colleague had which item that day. Repayments settle the oldest lunches first, so every lunch shows a clear Pending / Partially paid / Paid status without manual bookkeeping. People who owe can see their own tab once linked as friends.

## Operating Context
- Daily lunch outings with a regular group of colleagues; sometimes several lunches (lunch + snacks) per day.
- The user always pays the restaurant; colleagues repay later in cash or by wallet (eSewa, Khalti, Fonepay) or bank transfer.
- Currency is Nepalese Rupees (Rs.), fixed, 2 decimals. Gregorian calendar. Timezone Asia/Kathmandu; weeks start on Sunday.

## Capabilities and Constraints
- Accounts: username + email + name + password signup, login by username or email; Google and GitHub OAuth (buttons appear only when keys are configured). Default seeded client: `progress`.
- Single role today (CLIENT); admin monitoring roles are planned later.
- Colleagues: name, notes, "regular" flag; a built-in "Me" entry (my own food counts toward totals, never owed). Removing archives (history kept, restorable).
- Restaurants and menu items are private per user. Lunch lines snapshot name and price; custom one-off items and quantities are supported.
- Payments apply FIFO against a colleague's overall balance; overpayment becomes credit.
- Friends: search by username/email, request/accept, link a friend to one colleague entry (one-to-one), unfriending unlinks but keeps history.
- Public landing page at `/` for signed-out visitors (what it is, how it works, features, FAQ). It, sign-in and sign-up are pre-rendered for search engines and link previews; everything behind sign-in is `noindex`.
- Dashboard: total expenses, total outstanding, pending payment count, today/week/month totals, colleagues with balances. Reports: daily, weekly, monthly summaries with per-person breakdown.
- Stack: Angular 18 + Angular Material 18 frontend; Spring Boot 3.5 + Postgres backend.

## Brand Commitments
- Name: LunchLedger. No existing logo, colours or fonts; the visual identity is designed fresh (the base project's lavender theme is not carried over).
- Voice: friendly and casual, like a colleague keeping track ("Ram owes you Rs. 420", "All settled!"). Light warmth, never at the expense of clear numbers.

## Evidence on Hand
No real user data, testimonials or screenshots exist. Demo data used in development is synthetic.

## Product Principles
1. The money is always unambiguous: amounts, who owes whom, and status are readable at a glance and never rounded away.
2. Recording a lunch must be fast enough to finish at the table on a phone.
3. Friendly words, exact numbers: warmth lives in the copy, precision in the figures.
4. History is never rewritten: past lunches keep their prices; archiving hides, it doesn't erase.

## Accessibility & Inclusion
No product-specific requirement established; target WCAG 2.1 AA contrast and full keyboard use.
