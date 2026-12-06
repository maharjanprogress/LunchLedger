import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { METHOD_SHORT, rs } from '../core/format';
import { HandoverInfo, HandoverParty, Ledger, LedgerEntry } from '../core/models';
import { ChuktaComponent } from './chukta.component';
import { DayPipe, RsPipe } from './pipes';
import { StatusComponent } from './status.component';
import { EmptyComponent } from './empty.component';

/** A colleague's khata page: lunches, payments and tab handovers, newest first, with the running balance. */
@Component({
  selector: 'll-ledger',
  standalone: true,
  imports: [NgTemplateOutlet, RouterLink, MatButtonModule, MatIconModule, MatMenuModule, RsPipe, DayPipe, StatusComponent, ChuktaComponent, EmptyComponent],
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
                <span class="items">{{ itemsText(e.items) }}</span>
              } @else if (e.handover) {
                @let h = e.handover;
                @if (e.type === 'HANDOVER_IN') {
                <span class="title">
                  <mat-icon aria-hidden="true" class="ho">move_down</mat-icon>@if (h.lunchId) { Took over part of {{ giverName(h) }}’s lunch } @else { Took over {{ giverName(h) }}’s tab }
                  @if (manage()) { <ng-container *ngTemplateOutlet="actions; context: { $implicit: e }" /> }
                </span>
                <span class="items wrap">{{ inText(e) }}</span>
                @if (h.covers.length) {
                  <button type="button" class="more" (click)="toggle(e)" [attr.aria-expanded]="isOpen(e)">
                    <mat-icon aria-hidden="true">{{ isOpen(e) ? 'expand_less' : 'expand_more' }}</mat-icon>What {{ giverName(h) }} had
                  </button>
                  @if (isOpen(e)) {
                    <ul class="covers">
                      @for (c of h.covers; track $index) {
                        <li>
                          <span class="num">{{ c.date | day }}</span>
                          <span class="c-what"><b>{{ c.title }}</b>@if (c.items.length) { · {{ itemsText(c.items) }} }</span>
                          <span class="num r">{{ c.amount | rs }}</span>
                        </li>
                      }
                    </ul>
                  }
                }
                } @else {
                <span class="title">
                  <mat-icon aria-hidden="true" class="ho">move_up</mat-icon>{{ h.lunchId ? 'Part of lunch taken over' : 'Tab taken over' }}
                  @if (manage()) { <ng-container *ngTemplateOutlet="actions; context: { $implicit: e }" /> }
                </span>
                <span class="items wrap">{{ outText(h.parties) }}@if (e.note) { · {{ e.note }} }</span>
                }
              } @else {
                <span class="title"><mat-icon aria-hidden="true">payments</mat-icon>Paid you · {{ method(e) }}</span>
                @if (e.note) { <span class="items">{{ e.note }}</span> }
              }
            </div>
            @if (e.charge !== undefined && e.charge !== null) {
              <span class="amt r">{{ e.charge | rs }}</span>
            } @else {
              <span class="paid r num" [class.ho-out]="e.type === 'HANDOVER_OUT'">− {{ e.payment | rs }}</span>
            }
            @if (!self()) {
              <span class="st">
                @if (e.charge !== undefined && e.charge !== null && e.status) {
                  @if (e.status === 'PARTIAL') {
                    <ll-status status="PARTIAL" [label]="'Part paid · ' + (e.charge - (e.covered ?? 0) | rs) + ' left'" />
                  } @else if (e.status !== 'PAID') {
                    <ll-status [status]="e.status" />
                  }
                }
              </span>
              <span class="bal r num" [class.credit]="e.balanceAfter < 0">{{ e.balanceAfter | rs }}</span>
              @if (e.status === 'PAID') {
                <ll-chukta [animate]="e.type === 'LUNCH' && animateIds().includes(e.refId)" />
              }
            }
          </li>
        }
      </ol>
    }
    <ng-template #actions let-e>
      <button mat-icon-button class="act" [matMenuTriggerFor]="m" aria-label="Handover actions"><mat-icon>more_horiz</mat-icon></button>
      <mat-menu #m="matMenu">
        @if (e.handover.lunchId) {
          <!-- Made on a lunch: it changes with that lunch. -->
          <a mat-menu-item [routerLink]="['/lunches', e.handover.lunchId, 'edit']"><mat-icon>edit</mat-icon>Edit on the lunch</a>
          <a mat-menu-item [routerLink]="['/lunches', e.handover.lunchId]"><mat-icon>receipt_long</mat-icon>Open the lunch</a>
        } @else {
          <button mat-menu-item (click)="editHandover.emit(e.handover.handoverId)"><mat-icon>edit</mat-icon>Edit handover</button>
          <button mat-menu-item (click)="deleteHandover.emit(e.handover.handoverId)"><mat-icon>delete</mat-icon>Delete handover</button>
        }
      </mat-menu>
    </ng-template>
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
    .title mat-icon.ho { color: var(--ink-3); }
    .act { --mdc-icon-button-state-layer-size: 32px; width: 32px; height: 32px; padding: 4px; margin: -6px 0; }
    .act mat-icon { color: var(--ink-3); }
    .more { justify-self: start; display: inline-flex; align-items: center; gap: 2px; margin-top: 2px; padding: 2px 0; border: 0; background: none;
            font: inherit; font-size: var(--t-sm); color: var(--ballpoint); cursor: pointer; }
    .more:hover { text-decoration: underline; }
    .more mat-icon { width: 18px; height: 18px; font-size: 18px; }
    .covers { list-style: none; margin: 4px 0 2px; padding: 4px 0 0 10px; border-left: 2px solid var(--rule); display: grid; gap: 2px; font-size: var(--t-sm); color: var(--ink-2); }
    .covers li { display: grid; grid-template-columns: 84px minmax(0, 1fr) auto; gap: 10px; }
    .c-what { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .c-what b { font-weight: 500; color: var(--ink); }
    .paid.ho-out { color: var(--ink-2); }
    .items.wrap { white-space: normal; }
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
  /** Whose page this is: lets a handover row name the other people who shared it. */
  readonly colleagueId = input<number | null>(null);
  /** Owner's view: handover rows get edit/delete actions. */
  readonly manage = input(false);
  /** How to name the khata owner when they took part of a tab: "Me" on their own pages, their name on a friend's tab. */
  readonly selfName = input('Me');
  readonly editHandover = output<number>();
  readonly deleteHandover = output<number>();

  protected readonly rows = computed(() => [...this.ledger().entries].reverse());
  private open = signal<ReadonlySet<number>>(new Set());

  protected itemsText(items: LedgerEntry['items']): string {
    return items.map((i) => (i.quantity > 1 ? `${i.name} ×${i.quantity}` : i.name)).join(', ');
  }

  protected giverName(h: HandoverInfo): string {
    return h.fromSelf ? this.selfName() : h.fromName;
  }

  protected partyName(p: HandoverParty): string {
    return p.self ? this.selfName() : p.name;
  }

  /** "Ram Rs. 50.00 · Shyam Rs. 40.00" */
  protected outText(parties: HandoverParty[]): string {
    return 'By ' + parties.map((p) => `${this.partyName(p)} ${rs(p.amount)}`).join(' · ');
  }

  /** "Rs. 90.00 shared with Shyam (Rs. 40.00)", plus the note. */
  protected inText(e: LedgerEntry): string {
    const h = e.handover!;
    const others = h.parties.filter((p) => p.colleagueId !== this.colleagueId());
    const bits: string[] = [];
    if (others.length) bits.push(`${rs(h.total)} shared with ` + others.map((p) => `${this.partyName(p)} (${rs(p.amount)})`).join(', '));
    if (e.note) bits.push(e.note);
    return bits.join(' · ');
  }

  protected isOpen(e: LedgerEntry): boolean { return this.open().has(e.refId); }

  protected toggle(e: LedgerEntry): void {
    const next = new Set(this.open());
    if (!next.delete(e.refId)) next.add(e.refId);
    this.open.set(next);
  }

  protected method(e: LedgerEntry): string {
    return METHOD_SHORT[e.method ?? 'OTHER'];
  }
}
