import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ChuktaComponent } from './chukta.component';
import { StampComponent } from './stamp.component';

/**
 * A white example khata page lying on the red cover (sign-in cover and landing page).
 * Its colours are fixed: it is a sheet of paper in both themes.
 */
@Component({
  selector: 'll-sample-page',
  standalone: true,
  imports: [ChuktaComponent, StampComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <figure aria-label="Example page">
      <figcaption>Example page</figcaption>
      <div class="sr"><span class="d">Thu</span><span class="n">Ram · Momo ×2, Coke</span><span class="a">Rs. 420.00</span><ll-chukta [showStamp]="false" /><ll-stamp /></div>
      <div class="sr"><span class="d">Fri</span><span class="n">Ram · Thukpa</span><span class="a">Rs. 220.50</span></div>
      <div class="sr pay"><span class="d">Sat</span><span class="n">Ram paid by eSewa</span><span class="a">− Rs. 500.00</span></div>
      <div class="sr tot"><span class="d"></span><span class="n">Ram owes you</span><span class="a">Rs. 140.50</span></div>
    </figure>
  `,
  styles: `
    :host { display: block; max-width: 460px; container-type: inline-size; }
    figure { margin: 0; background: #fff; color: #1B2233; border-radius: 12px; padding: 8px 0; position: relative; box-shadow: 0 10px 30px rgba(40, 0, 10, .25); --ballpoint: #1D3C8F; --ok: #1E7A4C; --paper: #fff; }
    figure::before { content: ''; position: absolute; top: 0; bottom: 0; left: 58px; width: 1.5px; background: #EBB3BC; }
    figcaption { font-size: 12px; color: #65708A; padding: 4px 18px 6px 74px; }
    .sr { position: relative; display: grid; grid-template-columns: 40px 1fr auto; gap: 16px; padding: 9px 18px; border-top: 1px solid #ECEEF3; align-items: center; --chukta-left: 70px; --chukta-right: 0px; }
    .sr .d { color: #65708A; font-size: 14px; }
    .sr .a { font-variant-numeric: tabular-nums; color: #1D3C8F; font-weight: 600; white-space: nowrap; }
    .sr:first-of-type .a, .sr:first-of-type .n { color: #8A93A6; }
    .sr.pay .a { color: #1E7A4C; }
    .sr.tot { border-top: 1.5px solid #1D3C8F; font-weight: 600; }
    .sr > ll-stamp { position: absolute; right: 118px; top: calc(50% - 10px); }
    /* On a narrow page the stamp would sit on the words; the strike alone says settled (as on dense app rows). */
    @container (max-width: 400px) { .sr > ll-stamp { display: none; } }
  `,
})
export class SamplePageComponent {}
