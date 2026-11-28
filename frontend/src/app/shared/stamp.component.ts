import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** The khata's CHUKTA (settled) stamp, shared by the strike overlay and inline uses. */
@Component({
  selector: 'll-stamp',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `Chukta`,
  host: { '[class.pop]': 'pop()', 'aria-hidden': 'true' },
  styles: `
    :host {
      display: inline-block; transform: rotate(-5deg);
      border: 1.5px solid var(--ok); color: var(--ok); background: var(--paper);
      font-size: 11px; font-weight: 700; letter-spacing: .08em; text-transform: uppercase;
      padding: 0 6px; border-radius: 4px; line-height: 18px; white-space: nowrap;
    }
    :host(.pop) { animation: pop .35s var(--ease-out) .75s both; }
    @keyframes pop { from { opacity: 0; transform: rotate(-5deg) scale(1.4); } to { opacity: 1; transform: rotate(-5deg) scale(1); } }
  `,
})
export class StampComponent {
  readonly pop = input(false);
}
