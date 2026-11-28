import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ChuktaComponent } from '../../shared/chukta.component';

/** Bookcloth cover on the left with a sample khata page; the form on the right. */
@Component({
  selector: 'll-auth-frame',
  standalone: true,
  imports: [ChuktaComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="frame">
      <section class="cover">
        <div class="brand"><img src="favicon.svg" alt="" width="36" height="36"><span>LunchLedger</span></div>
        <h1>Who ate what. Who owes what. Sorted.</h1>
        <p class="lede">Tap what each colleague had, and LunchLedger keeps the khata: shares, repayments, and who still owes you.</p>
        <figure class="sample" aria-label="Example page">
          <figcaption>Example page</figcaption>
          <div class="sr"><span class="d">Thu</span><span class="n">Ram · Momo ×2, Coke</span><span class="a">Rs. 420.00</span><ll-chukta /></div>
          <div class="sr"><span class="d">Fri</span><span class="n">Ram · Thukpa</span><span class="a">Rs. 220.50</span></div>
          <div class="sr pay"><span class="d">Sat</span><span class="n">Ram paid by eSewa</span><span class="a">− Rs. 500.00</span></div>
          <div class="sr tot"><span class="d"></span><span class="n">Ram owes you</span><span class="a">Rs. 140.50</span></div>
        </figure>
      </section>
      <section class="form-side">
        <div class="form-wrap"><ng-content /></div>
      </section>
    </div>
  `,
  styles: `
    .frame { min-height: 100vh; display: grid; grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr); }
    .cover { background: var(--cloth); color: var(--cloth-ink); padding: 48px 56px; display: flex; flex-direction: column; gap: 20px; justify-content: center; }
    .brand { display: flex; align-items: center; gap: 12px; font-weight: 700; font-size: 22px; position: absolute; top: 32px; }
    .brand img { border-radius: 9px; box-shadow: 0 0 0 1.5px rgba(255,255,255,.5); }
    h1 { font-size: 40px; line-height: 1.1; font-weight: 700; letter-spacing: -0.02em; max-width: 14ch; }
    .lede { color: var(--cloth-ink-2); max-width: 44ch; font-size: 18px; }
    .sample { margin: 12px 0 0; background: #fff; color: #1B2233; border-radius: 12px; padding: 8px 0; max-width: 460px; position: relative; box-shadow: 0 10px 30px rgba(40, 0, 10, .25); --ballpoint: #1D3C8F; --ok: #1E7A4C; --paper: #fff; }
    .sample::before { content: ''; position: absolute; top: 0; bottom: 0; left: 58px; width: 1.5px; background: #EBB3BC; }
    figcaption { font-size: 12px; color: #65708A; padding: 4px 18px 6px 74px; }
    .sr { position: relative; display: grid; grid-template-columns: 40px 1fr auto; gap: 16px; padding: 9px 18px; border-top: 1px solid #ECEEF3; align-items: center; --chukta-left: 70px; --chukta-right: 0px; --stamp-right: 118px; }
    .sr .d { color: #65708A; font-size: 14px; }
    .sr .a { font-variant-numeric: tabular-nums; color: #1D3C8F; font-weight: 600; white-space: nowrap; }
    .sr:first-of-type .a, .sr:first-of-type .n { color: #8A93A6; }
    .sr.pay .a { color: #1E7A4C; }
    .sr.tot { border-top: 1.5px solid #1D3C8F; font-weight: 600; }
    .form-side { background: var(--ground); display: grid; place-items: center; padding: 40px 24px; }
    .form-wrap { width: 100%; max-width: 400px; }
    @media (max-width: 900px) {
      .frame { grid-template-columns: 1fr; }
      .cover { padding: 76px 22px 26px; gap: 12px; }
      .brand { top: 22px; font-size: 19px; }
      h1 { font-size: 28px; max-width: 20ch; }
      .lede { font-size: 16px; }
      .sample { display: none; }
      .form-side { place-items: start center; padding: 24px 18px 40px; }
    }
  `,
})
export class AuthFrameComponent {}
