import { isPlatformServer } from '@angular/common';
import { ChangeDetectionStrategy, Component, PLATFORM_ID, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SamplePageComponent } from '../../shared/sample-page.component';

/**
 * The public front page for signed-out visitors, pre-rendered at build time for search engines and link previews.
 * Front cover (cloth) with the pitch, ruled paper inside, back cover with the closing call to action.
 * Plain HTML only (no icon font), so the indexed text is exactly the copy below.
 */
@Component({
  standalone: true,
  imports: [RouterLink, SamplePageComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="landing" [attr.data-ssg]="ssg">
      <header class="cover">
        <div class="wrap">
          <nav class="top" aria-label="LunchLedger">
            <a class="brand" routerLink="/"><img src="favicon.svg" alt="" width="32" height="32"><span>LunchLedger</span></a>
            <div class="top-links">
              <a class="quiet" routerLink="/login">Sign in</a>
              <a class="btn wide-only" routerLink="/register">Create account</a>
            </div>
          </nav>
          <div class="hero">
            <div>
              <h1>Split office lunches by who ate what.</h1>
              <p class="lede">You pay the bill, then tap what each coworker had. LunchLedger works out every share, keeps track of who has paid you back, and shows who still owes you.</p>
              <div class="cta">
                <a class="btn big" routerLink="/register">Start your lunch ledger</a>
                <a class="quiet" routerLink="/login">I already have an account</a>
              </div>
            </div>
            <ll-sample-page />
          </div>
        </div>
      </header>

      <main class="wrap inside">
        <section aria-labelledby="how">
          <h2 id="how">How it works</h2>
          <p class="sec-sub">Three steps, and the last one mostly takes care of itself.</p>
          <ol class="sheet ruled steps">
            <li>
              <span class="n">1</span>
              <div><h3>Save the menu once</h3><p>Add the places you eat at and what things cost. After that, every item is a single tap.</p></div>
            </li>
            <li>
              <span class="n">2</span>
              <div><h3>Tap who had what</h3><p>At the table, pick each coworker and tap their items. Second helpings and off-menu extras are fine.</p></div>
            </li>
            <li>
              <span class="n">3</span>
              <div><h3>Collect and cross off</h3><p>When someone pays you back, in cash or by transfer, note it down. Their oldest lunches are cleared first, and every settled line gets crossed off.</p></div>
            </li>
          </ol>
        </section>

        <section aria-labelledby="features">
          <h2 id="features">Everything a lunch tab needs</h2>
          <p class="sec-sub">No spreadsheets, no mental maths, no awkward reminders.</p>
          <dl class="sheet features">
            <div><dt>Shares, item by item</dt><dd>Everyone pays for exactly what they ate, quantities included. Your own food counts toward the bill but is never owed.</dd></div>
            <div><dt>Repayments that settle themselves</dt><dd>Record cash, wallet or bank payments. They clear each person's oldest lunches first, and anything extra becomes credit.</dd></div>
            <div><dt>Status at a glance</dt><dd>Every lunch shows Unpaid, Part paid or Paid, so "how much do I owe you?" always has an instant answer.</dd></div>
            <div><dt>A bill for the counter</dt><dd>Flip any lunch into a bill that adds up every item, ready to show the cashier.</dd></div>
            <div><dt>Coworkers can check their own tab</dt><dd>Link a coworker as a friend and they get a read-only view of what they owe you, and why.</dd></div>
            <div><dt>Reports by day, week or month</dt><dd>See what lunches cost, how much of it was yours, and each person's share.</dd></div>
            <div><dt>Made for your phone</dt><dd>Record a whole lunch before the plates are cleared. It runs in any browser, in light or dark mode.</dd></div>
          </dl>
        </section>

        <section aria-labelledby="faq">
          <h2 id="faq">Questions people ask</h2>
          <div class="sheet faq">
            <div><h3>Do my coworkers need an account?</h3><p>No. Coworkers are just names in your ledger. If one of them signs up and you link them as a friend, they can see their own tab.</p></div>
            <div><h3>What if someone pays back too much?</h3><p>The extra is kept as credit and goes toward their next lunch.</p></div>
            <div><h3>Can I add something that isn't on the menu?</h3><p>Yes. Add it as a one-off item with its own price. Past lunches keep the prices they were recorded at, even if the menu changes later.</p></div>
            <div><h3>Is there an app to install?</h3><p>No. LunchLedger runs in your phone's or computer's browser, so there's nothing to download.</p></div>
            <div><h3>Who can see my lunches?</h3><p>Only you. Your restaurants, coworkers and lunches are private. A coworker you link as a friend sees only their own tab.</p></div>
          </div>
        </section>
      </main>

      <footer class="cover back">
        <div class="wrap">
          <div class="end">
            <h2>Stop keeping the lunch maths in your head.</h2>
            <a class="btn big" routerLink="/register">Create your account</a>
          </div>
          <div class="foot">
            <span>LunchLedger · Split lunch bills with coworkers, item by item</span>
            <nav aria-label="Account">
              <a routerLink="/login">Sign in</a>
              <a routerLink="/register">Create account</a>
            </nav>
          </div>
        </div>
      </footer>
    </div>
  `,
  styles: `
    .landing { min-height: 100vh; display: flex; flex-direction: column; }
    .wrap { width: 100%; max-width: 1120px; margin: 0 auto; padding: 0 36px; }

    /* Covers: the cloth binding, front and back. */
    .cover { background: var(--cloth); color: var(--cloth-ink); }
    .cover :focus-visible { outline-color: #fff; }
    .top { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 24px 0; }
    .brand { display: flex; align-items: center; gap: 12px; font-weight: 700; font-size: 22px; color: inherit; text-decoration: none; }
    .brand img { border-radius: 9px; box-shadow: 0 0 0 1.5px rgba(255, 255, 255, .5); }
    .top-links { display: flex; align-items: center; gap: 20px; }
    .quiet { color: var(--cloth-ink); font-weight: 600; text-decoration: none; }
    .quiet:hover { text-decoration: underline; }
    .btn {
      display: inline-flex; align-items: center; justify-content: center; height: 40px; padding: 0 18px; border-radius: 10px;
      background: var(--rail-active-bg); color: var(--rail-active-ink); font-weight: 600; text-decoration: none; white-space: nowrap;
      transition: box-shadow .15s var(--ease-out);
    }
    .btn:hover { box-shadow: 0 0 0 4px rgba(255, 255, 255, .22); }
    .btn.big { height: 48px; padding: 0 24px; }
    .hero { display: grid; grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr); gap: 48px; align-items: center; padding: 32px 0 80px; }
    h1 { font-size: 40px; line-height: 1.1; font-weight: 700; letter-spacing: -0.02em; max-width: 14ch; }
    .lede { color: var(--cloth-ink-2); font-size: 18px; max-width: 44ch; margin-top: 16px; }
    .cta { display: flex; flex-wrap: wrap; align-items: center; gap: 14px 24px; margin-top: 28px; }
    .hero ll-sample-page { justify-self: end; width: 100%; }

    /* Inside: ruled paper on the desk. */
    .inside { max-width: 920px; display: grid; gap: 56px; padding-top: 56px; padding-bottom: 64px; }
    h2 { font-size: var(--t-lg); line-height: 1.2; font-weight: 700; letter-spacing: -0.01em; }
    h3, dt { font-size: var(--t-md); font-weight: 600; color: var(--ink); }
    .sec-sub { color: var(--ink-2); margin-top: 6px; }
    .sheet { margin: 18px 0 0; padding: 0; }
    .steps { list-style: none; }
    .steps li { display: grid; grid-template-columns: 32px minmax(0, 1fr); gap: 28px; padding: 16px 20px 16px 16px; border-bottom: 1px solid var(--rule-soft); }
    .steps .n { width: 32px; height: 32px; border-radius: 50%; border: 1px solid var(--rule); display: grid; place-items: center; font-weight: 600; color: var(--ink-2); font-variant-numeric: tabular-nums; }
    .steps p, .features dd, .faq p { color: var(--ink-2); }
    .features > div { display: grid; grid-template-columns: 260px minmax(0, 1fr); gap: 24px; padding: 14px 20px; border-bottom: 1px solid var(--rule-soft); }
    .features dd { margin: 0; }
    .faq > div { padding: 16px 20px; border-bottom: 1px solid var(--rule-soft); }
    .faq p { margin-top: 2px; }
    .steps li:last-child, .features > div:last-child, .faq > div:last-child { border-bottom: 0; }

    .back { margin-top: auto; }
    .end { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 20px 32px; padding: 44px 0 32px; border-bottom: 1px solid rgba(255, 255, 255, .2); }
    .end h2 { max-width: 24ch; }
    .foot { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 8px 24px; padding: 18px 0 28px; font-size: var(--t-sm); color: var(--cloth-ink-2); }
    .foot nav { display: flex; gap: 20px; }
    .foot a { color: inherit; }

    @media (max-width: 900px) {
      .wrap { padding: 0 18px; }
      .top { padding: 18px 0; }
      .brand { font-size: 19px; }
      .wide-only { display: none; }
      .hero { grid-template-columns: 1fr; gap: 32px; padding: 20px 0 40px; }
      h1 { font-size: 28px; max-width: 20ch; }
      .lede { font-size: 16px; }
      .hero ll-sample-page { justify-self: start; }
      .inside { gap: 40px; padding-top: 40px; padding-bottom: 48px; }
    }
    @media (max-width: 720px) {
      .steps li { gap: 16px; padding: 14px 14px 14px 12px; }
      .features > div { grid-template-columns: 1fr; gap: 2px; padding: 14px; }
      .faq > div { padding: 14px; }
      .end { padding: 32px 0 24px; }
    }
  `,
})
export class LandingPage {
  /** Marks the pre-rendered copy; hydration drops it. index.html hides marked pages from signed-in visitors while the app starts. */
  protected readonly ssg = isPlatformServer(inject(PLATFORM_ID)) ? '' : null;
}
