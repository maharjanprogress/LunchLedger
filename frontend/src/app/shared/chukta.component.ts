import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { StampComponent } from './stamp.component';

/**
 * The khata's settled mark: a ballpoint diagonal across the row and a small CHUKTA stamp.
 * Place inside a positioned row. With [animate] the stroke draws itself once.
 */
@Component({
  selector: 'll-chukta',
  standalone: true,
  imports: [StampComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg class="line" viewBox="0 0 100 10" preserveAspectRatio="none" aria-hidden="true">
      <path d="M0.5 7.2 C 30 6.2, 62 4.4, 99.5 2.6" pathLength="100" [class.draw]="animate()" vector-effect="non-scaling-stroke" />
    </svg>
    @if (showStamp()) { <ll-stamp class="at" [pop]="animate()" /> }
    <span class="sr-only">Settled</span>
  `,
  styles: `
    :host { position: absolute; inset: 0 var(--chukta-right, 0) 0 var(--chukta-left, 0); pointer-events: none; display: block; }
    .line { position: absolute; left: 0; right: 0; top: calc(50% - 6px); width: 100%; height: 12px; overflow: visible; }
    path { fill: none; stroke: var(--ballpoint); stroke-width: 1.6px; stroke-linecap: round; opacity: .55; }
    path.draw { stroke-dasharray: 100; stroke-dashoffset: 100; animation: draw .7s var(--ease-out) .15s forwards; }
    .at { position: absolute; right: var(--stamp-right, 8px); top: calc(50% - 10px); }
    @keyframes draw { to { stroke-dashoffset: 0; } }
  `,
})
export class ChuktaComponent {
  readonly animate = input(false);
  readonly showStamp = input(true);
}
