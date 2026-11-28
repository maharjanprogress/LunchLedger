import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { LunchStatus, ShareStatus } from '../core/models';

type AnyStatus = ShareStatus | LunchStatus | 'OWES' | 'CREDIT' | 'CLEAR';

const MAP: Record<AnyStatus, { label: string; icon: string; tone: string }> = {
  PENDING: { label: 'Unpaid', icon: 'schedule', tone: 'warn' },
  PARTIAL: { label: 'Part paid', icon: 'timelapse', tone: 'partial' },
  PAID: { label: 'Paid', icon: 'check_circle', tone: 'ok' },
  SETTLED: { label: 'Settled', icon: 'check_circle', tone: 'ok' },
  SELF: { label: 'Yours', icon: 'person', tone: 'plain' },
  OWES: { label: 'Owes you', icon: 'schedule', tone: 'warn' },
  CREDIT: { label: 'In credit', icon: 'savings', tone: 'partial' },
  CLEAR: { label: 'All settled', icon: 'check_circle', tone: 'ok' },
};

/** A status said once: icon + word in the state's colour. */
@Component({
  selector: 'll-status',
  standalone: true,
  imports: [MatIconModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<mat-icon aria-hidden="true">{{ s().icon }}</mat-icon><span>{{ label() || s().label }}</span>`,
  host: { '[class]': '"tone-" + s().tone' },
  styles: `
    :host { display: inline-flex; align-items: center; gap: 4px; font-size: var(--t-sm); font-weight: 500; white-space: nowrap; }
    mat-icon { width: 16px; height: 16px; font-size: 16px; }
    :host(.tone-warn) { color: var(--warn); }
    :host(.tone-partial) { color: var(--partial); }
    :host(.tone-ok) { color: var(--ok); }
    :host(.tone-plain) { color: var(--ink-2); }
  `,
})
export class StatusComponent {
  readonly status = input.required<AnyStatus>();
  readonly label = input<string | null>(null);
  protected readonly s = computed(() => MAP[this.status()]);
}
