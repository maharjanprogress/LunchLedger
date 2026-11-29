import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { METHOD_SHORT } from '../core/format';
import { Ledger, LedgerEntry } from '../core/models';
import { ChuktaComponent } from './chukta.component';
import { DayPipe, RsPipe } from './pipes';
import { StatusComponent } from './status.component';
import { EmptyComponent } from './empty.component';

/** A colleague's khata page: lunches and payments, newest first, with the running balance. */
@Component({
  selector: 'll-ledger',
  standalone: true,
  imports: [RouterLink, MatIconModule, RsPipe, DayPipe, StatusComponent, ChuktaComponent, EmptyComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (rows().length === 0) {
      <ll-empty icon="menu_book" title="Nothing on this page yet"
                [text]="self() ? 'Lunches where you had something show up here.' : 'Lunches and payments will be written here as they happen.'" />
    } @else {
      <div class="head" [class.self]="self()" aria-hidden="true">
        <span>Date</span><span>Entry</span><span class="r">Amount</span>
        @if (!self()) { <span>Status</span><span class="r">Balance</span> }
      </div>
      <ol class="rows" [class.self]="self()">
        @for (e of rows(); track e.type + e.refId) {
          <li class="row" [class.payment]="e.type === 'PAYMENT'" [class.done]="!self() && e.status === 'PAID'">
            <span class="date num">{{ e.date | day }}</span>
            <div class="entry">
              @if (e.type === 'LUNCH') {
                @if (linkLunches()) {
                  <a [routerLink]="['/lunches', e.refId]" class="title">{{ e.title }}</a>
                } @else {
                  <span class="title">{{ e.title }}</span>
                }
                <span class="items">{{ itemsText(e) }}</span>
              } @else {
                <span class="title"><mat-icon aria-hidden="true">payments</mat-icon>Paid you · {{ method(e) }}</span>
                @if (e.note) { <span class="items">{{ e.note }}</span> }
              }
            </div>
            @if (e.type === 'LUNCH') {
              <span class="amt r">{{ e.charge | rs }}</span>
            } @else {
              <span class="paid r num">− {{ e.payment | rs }}</span>
            }
            @if (!self()) {
              <span class="st">
                @if (e.type === 'LUNCH' && e.status) {
                  @if (e.status === 'PARTIAL') {
                    <ll-status status="PARTIAL" [label]="'Part paid · ' + ((e.charge ?? 0) - (e.covered ?? 0) | rs) + ' left'" />
                  } @else if (e.status !== 'PAID') {
                    <ll-status [status]="e.status" />
                  }
                }
              </span>
              <span class="bal r num" [class.credit]="e.balanceAfter < 0">{{ e.balanceAfter | rs }}</span>
              @if (e.type === 'LUNCH' && e.status === 'PAID') {
                <ll-chukta [animate]="animateIds().includes(e.refId)" />
              }
            }
          </li>
        }
      </ol>
    }
  `,
  styles: `
    :host { display: block; }
    .head, .row { display: grid; grid-template-columns: 92px minmax(0, 1fr) 128px 190px 120px; gap: 16px; align-items: center; padding: 0 20px; }
    .rows.self .row, .head.self { grid-template-columns: 92px minmax(0, 1fr) 128px; }
    .head { font-size: var(--t-sm); color: var(--ink-2); padding-top: 10px; padding-bottom: 8px; border-bottom: 1px solid var(--rule); }
    .rows { list-style: none; margin: 0; padding: 0; }
    .row { position: relative; min-height: 60px; padding-top: 10px; padding-bottom: 10px; border-bottom: 1px solid var(--rule-soft); --chukta-left: 108px; --chukta-right: 136px; }
    .row:last-child { border-bottom: 0; }
    .r { text-align: right; }
    .date { color: var(--ink-2); font-size: var(--t-sm); }
    .entry { min-width: 0; display: grid; }
    .title { font-weight: 600; color: var(--ink); text-decoration: none; display: inline-flex; align-items: center; gap: 6px; }
    a.title:hover { color: var(--ballpoint); text-decoration: underline; }
    .title mat-icon { width: 18px; height: 18px; font-size: 18px; color: var(--ok); }
    .items { font-size: var(--t-sm); color: var(--ink-2); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .paid { color: var(--ok); font-weight: 600; }
    .bal { color: var(--ink-2); }
    .bal.credit { color: var(--partial); }
    .row.done .amt, .row.done .title, .row.done .items { color: var(--ink-3); }
    @media (max-width: 760px) {
      .head { display: none; }
      .row, .rows.self .row { grid-template-columns: minmax(0, 1fr) auto; grid-template-areas: 'entry amt' 'date bal' 'st st'; gap: 2px 12px; padding: 12px 14px; --chukta-left: 0px; --chukta-right: 0px; --stamp-right: 116px; }
      .entry { grid-area: entry; } .date { grid-area: date; }
      .amt, .paid { grid-area: amt; } .bal { grid-area: bal; font-size: var(--t-sm); } .st { grid-area: st; }
      .rows.self .row { grid-template-areas: 'entry amt' 'date date'; }
    }
  `,
})
export class LedgerComponent {
  readonly ledger = input.required<Ledger>();
  readonly self = input(false);
  readonly linkLunches = input(true);
  /** Lunch ids that just became settled: their chukta strike animates. */
  readonly animateIds = input<number[]>([]);

  protected readonly rows = computed(() => [...this.ledger().entries].reverse());

  protected itemsText(e: LedgerEntry): string {
    return e.items.map((i) => (i.quantity > 1 ? `${i.name} ×${i.quantity}` : i.name)).join(', ');
  }

  protected method(e: LedgerEntry): string {
    return METHOD_SHORT[e.method ?? 'OTHER'];
  }
}
