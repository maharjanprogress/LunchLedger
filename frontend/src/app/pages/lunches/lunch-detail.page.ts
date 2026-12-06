import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural, rs } from '../../core/format';
import { LunchDetail, Participant, ShareStatus } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { ChuktaComponent } from '../../shared/chukta.component';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { DayPipe, RsPipe } from '../../shared/pipes';
import { StatusComponent } from '../../shared/status.component';
import { StampComponent } from '../../shared/stamp.component';

interface BillLine { key: string; name: string; fromMenu: boolean; unitPrice: number; quantity: number; amount: number; }

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatButtonToggleModule, MatIconModule, MatProgressSpinnerModule, AvatarComponent, ChuktaComponent, EmptyComponent, StatusComponent, StampComponent, RsPipe, DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <a mat-button routerLink="/lunches" class="back"><mat-icon>arrow_back</mat-icon>Lunches</a>
      @if (lunch(); as l) {
        <header class="page-head">
          <div>
            <h1>{{ l.restaurantName }}</h1>
            <p class="sub">{{ l.lunchDate | day: 'long' }} · {{ plural(l.participants.length, 'person', 'people') }}@if (l.note) { · {{ l.note }} }</p>
          </div>
          <div class="actions">
            <button mat-button (click)="remove(l)"><mat-icon>delete</mat-icon>Delete</button>
            <a mat-stroked-button [routerLink]="['/lunches', l.id, 'edit']"><mat-icon>edit</mat-icon>Edit</a>
          </div>
        </header>

        <dl class="strip">
          <div><dt>Bill total</dt><dd>{{ l.total | rs }}</dd></div>
          <div><dt>Still to collect</dt><dd>{{ l.outstanding | rs }}</dd></div>
          <div><dt>Status</dt><dd><ll-status [status]="l.status" /></dd></div>
        </dl>

        <mat-button-toggle-group class="view" [value]="view()" (change)="view.set($event.value)" aria-label="Show this lunch">
          <mat-button-toggle value="person">By person</mat-button-toggle>
          <mat-button-toggle value="bill">Bill</mat-button-toggle>
        </mat-button-toggle-group>

        @if (view() === 'bill') {
        <section class="sheet ruled bill">
          <table>
            <caption class="sr-only">Bill for {{ l.restaurantName }}, {{ l.lunchDate | day: 'long' }}</caption>
            <thead>
              <tr><th class="q" scope="col">Qty</th><th class="it" scope="col">Item</th><th class="rate" scope="col">Rate</th><th class="sum" scope="col">Amount</th></tr>
            </thead>
            <tbody>
              @for (b of bill(); track b.key) {
                <tr>
                  <td class="q num">{{ b.quantity }}</td>
                  <td class="it">{{ b.name }}<span class="each num">{{ b.unitPrice | rs }} each</span></td>
                  <td class="rate num">{{ b.unitPrice | rs }}</td>
                  <td class="sum amt">{{ b.amount | rs }}</td>
                </tr>
              }
            </tbody>
            <tfoot>
              <tr><td class="q num">{{ billQuantity() }}</td><th class="it" scope="row">Total</th><td class="rate"></td><td class="sum amt">{{ l.total | rs }}</td></tr>
            </tfoot>
          </table>
        </section>
        } @else {
        <section class="sheet ruled">
          @for (p of l.participants; track p.colleagueId) {
            @let st = netStatus(p);
            <div class="person" [class.done]="st === 'PAID'">
              <ll-avatar [name]="p.name" [id]="p.colleagueId" [self]="p.self" [size]="32" />
              <div class="body">
                <div class="top">
                  <a class="nm" [routerLink]="['/colleagues', p.colleagueId]">{{ p.self ? 'Me' : p.name }}</a>
                  @if (p.archived) { <span class="tag">archived</span> }
                  <span class="share amt">{{ p.amount | rs }}</span>
                </div>
                <div class="struck">
                <ul class="lines">
                  @for (i of p.items; track i.id) {
                    <li><span>{{ i.itemName }}@if (!i.foodItemId) { <em>custom</em> }</span><span class="num muted">{{ i.quantity }} × {{ i.unitPrice | rs }}</span><span class="num">{{ i.lineTotal | rs }}</span></li>
                  }
                </ul>
                @if (p.handedOver > 0) {
                  <p class="ho"><mat-icon aria-hidden="true">move_down</mat-icon>{{ takenBy(l, p.colleagueId) }}
                    · {{ p.self ? 'you pay' : 'pays' }} <b class="num">{{ p.amount - p.handedOver | rs }}</b></p>
                }
                @if (st === 'PAID') { <ll-chukta [showStamp]="false" /> }
                </div>
                <div class="st">
                  @if (st === 'PARTIAL') { <ll-status status="PARTIAL" [label]="'Part paid · ' + (p.amount - p.paidAmount | rs) + ' left'" /> }
                  @else if (st === 'PENDING') { <ll-status status="PENDING" /> }
                  @else if (st === 'SELF') { <ll-status status="SELF" label="Your own food" /> }
                  @else if (st === 'COVERED') { <ll-status status="PAID" label="All taken over" /> }
                  @else if (st === 'PAID') { <ll-stamp /><span class="sr-only">Paid</span> }
                </div>
              </div>
            </div>
          }
          @for (t of takers(l); track t.key) {
            <div class="person taker" [class.done]="t.status === 'PAID'">
              <ll-avatar [name]="t.name" [id]="t.colleagueId" [self]="t.self" [size]="32" />
              <div class="body">
                <div class="top">
                  <a class="nm" [routerLink]="['/colleagues', t.colleagueId]">{{ t.self ? 'Me' : t.name }}</a>
                  @if (t.archived) { <span class="tag">archived</span> }
                  <span class="share amt">{{ t.amount | rs }}</span>
                </div>
                <p class="ho"><mat-icon aria-hidden="true">move_down</mat-icon>Took over part of {{ t.fromSelf ? 'my' : t.fromName + '’s' }} share</p>
                <div class="st">
                  @if (t.status === 'PARTIAL') { <ll-status status="PARTIAL" [label]="'Part paid · ' + (t.amount - t.paidAmount | rs) + ' left'" /> }
                  @else if (t.status === 'PENDING') { <ll-status status="PENDING" /> }
                  @else if (t.status === 'SELF') { <ll-status status="SELF" label="Now my own spending" /> }
                  @else if (t.status === 'PAID') { <ll-stamp /><span class="sr-only">Paid</span> }
                </div>
              </div>
            </div>
          }
        </section>
        <p class="hint">Payments settle each person's oldest lunches first, so a lunch is crossed off once their payments reach it.</p>
        }
      } @else if (missing()) {
        <ll-empty icon="search_off" title="That lunch isn't in your khata" text="It may have been deleted." />
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .back { margin: -8px 0 8px -12px; }
    .strip { margin: 0 0 20px; }
    .view { margin-bottom: 12px; }
    .strip dd ll-status { font-size: var(--t-md); }
    .person { position: relative; display: grid; grid-template-columns: 32px minmax(0, 1fr); gap: 28px; padding: 14px 20px 14px 16px; border-bottom: 1px solid var(--rule-soft); --chukta-left: 76px; --chukta-right: 0px; }
    .person .st { position: relative; z-index: 1; }
    .person:last-child { border-bottom: 0; }
    .top { display: flex; align-items: baseline; gap: 10px; }
    .nm { font-weight: 600; color: var(--ink); text-decoration: none; }
    .nm:hover { color: var(--ballpoint); text-decoration: underline; }
    .tag { font-size: 12px; color: var(--ink-3); border: 1px solid var(--rule); border-radius: 6px; padding: 0 6px; }
    .share { margin-left: auto; font-size: var(--t-md); }
    .lines { list-style: none; margin: 4px 0 6px; padding: 0; }
    .lines li { display: grid; grid-template-columns: minmax(0, 1fr) auto 110px; gap: 16px; font-size: var(--t-sm); color: var(--ink-2); padding: 2px 0; }
    .lines li span:last-child { text-align: right; }
    .lines em { font-style: normal; font-size: 12px; color: var(--ink-3); margin-left: 6px; }
    .struck { position: relative; --chukta-left: 0px; --chukta-right: 0px; }
    .person.done .nm, .person.done .share, .person.done .lines { color: var(--ink-3); }
    .st ll-stamp { margin-top: 4px; }
    .ho { display: flex; align-items: center; gap: 6px; margin: 0 0 6px; font-size: var(--t-sm); color: var(--ink-2); }
    .ho mat-icon { width: 16px; height: 16px; font-size: 16px; color: var(--ink-3); flex: none; }
    .ho b { color: var(--ink); font-weight: 600; }
    .hint { color: var(--ink-3); font-size: var(--t-sm); margin-top: 12px; }
    /* Bill view: the quantity sits in the margin gutter, where the avatar goes in the person view. */
    .bill table { width: 100%; border-collapse: collapse; }
    .bill th, .bill td { padding: 12px 0; text-align: left; vertical-align: baseline; }
    .bill thead th { font-size: var(--t-sm); font-weight: 400; color: var(--ink-2); padding-top: 10px; padding-bottom: 8px; border-bottom: 1px solid var(--rule); }
    .bill tbody tr + tr { border-top: 1px solid var(--rule-soft); }
    .bill tfoot tr { border-top: 1px solid var(--rule); }
    .bill .q { box-sizing: content-box; width: 32px; padding-left: 16px; text-align: center; }
    .bill .it { padding-left: 28px; padding-right: 16px; overflow-wrap: anywhere; }
    .bill .rate, .bill .sum { width: 1%; padding-left: 24px; text-align: right; white-space: nowrap; }
    .bill .rate { color: var(--ink-2); }
    .bill .sum { padding-right: 20px; }
    .bill .each { display: none; }
    .bill tfoot th, .bill tfoot .q { font-weight: 600; color: var(--ink); }
    .bill tfoot .sum { font-size: var(--t-md); }
    @media (max-width: 720px) {
      .person { gap: 16px; padding: 12px 14px 12px 12px; --chukta-left: 56px; }
      .lines li { grid-template-columns: minmax(0, 1fr) auto; }
      .lines li span:nth-child(2) { display: none; }
      .bill .q { padding-left: 12px; }
      .bill .it { padding-left: 16px; padding-right: 12px; }
      .bill .rate { display: none; }
      .bill .each { display: block; font-size: var(--t-sm); color: var(--ink-2); }
      .bill .sum { padding-right: 14px; }
    }
  `,
})
export class LunchDetailPage {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private router = inject(Router);
  private refresh = inject(RefreshService);
  protected plural = plural;

  readonly id = input.required<string>();
  protected lunch = signal<LunchDetail | null>(null);
  protected missing = signal(false);
  protected view = signal<'person' | 'bill'>('person');

  /** Everyone's lines merged the way the restaurant rings them up: same item at the same price is one line. */
  protected bill = computed<BillLine[]>(() => {
    const lines = new Map<string, BillLine>();
    for (const p of this.lunch()?.participants ?? []) {
      for (const i of p.items) {
        const name = i.itemName.trim();
        const key = `${name.toLocaleLowerCase()}|${i.unitPrice}`;
        const fromMenu = i.foodItemId != null;
        const b = lines.get(key);
        if (!b) lines.set(key, { key, name, fromMenu, unitPrice: i.unitPrice, quantity: i.quantity, amount: i.lineTotal });
        else {
          b.quantity += i.quantity; b.amount += i.lineTotal;
          // A typed-in "chicken momo" joins the menu's "Chicken Momo"; show the menu's spelling.
          if (fromMenu && !b.fromMenu) { b.name = name; b.fromMenu = true; }
        }
      }
    }
    return [...lines.values()]
      .map((b) => ({ ...b, amount: Math.round(b.amount * 100) / 100 }))
      .sort((a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base' }) || a.unitPrice - b.unitPrice);
  });
  /** A share's status over what is left after others took over part of it on this lunch. */
  protected netStatus(p: Participant): ShareStatus | 'COVERED' {
    if (p.self || !p.handedOver) return p.status;
    const net = p.amount - p.handedOver;
    if (net <= 0.004) return 'COVERED';
    const paid = Math.max(0, p.paidAmount - p.handedOver);
    return paid <= 0.004 ? 'PENDING' : paid + 0.004 >= net ? 'PAID' : 'PARTIAL';
  }

  /** "Babita Rs. 90.00, Me Rs. 20.00 took over Rs. 110.00" */
  protected takenBy(l: LunchDetail, giverId: number): string {
    const h = l.handovers.find((x) => x.fromColleagueId === giverId);
    if (!h) return '';
    return h.parts.map((t) => `${t.self ? 'Me' : t.name} ${rs(t.amount)}`).join(', ') + ` took over ${rs(h.total)}`;
  }

  /** Everyone who took over part of someone's share here, as their own rows. */
  protected takers(l: LunchDetail) {
    return l.handovers.flatMap((h) => h.parts.map((t) => ({
      ...t, key: `${h.id}-${t.colleagueId}`, fromName: h.fromName, fromSelf: h.fromSelf,
    })));
  }

  protected billQuantity = computed(() => this.bill().reduce((n, b) => n + b.quantity, 0));

  ngOnInit(): void {
    this.api.lunch(+this.id()).subscribe({ next: (l) => this.lunch.set(l), error: () => this.missing.set(true) });
  }

  remove(l: LunchDetail): void {
    confirm(this.dialog, {
      title: 'Delete this lunch?',
      message: `${l.restaurantName} on this day will be removed and everyone's balance recalculated. Payments stay recorded.`,
      confirm: 'Delete lunch', danger: true,
    }).subscribe((ok) => {
      if (!ok) return;
      this.api.deleteLunch(l.id).subscribe({
        next: () => { this.toast.ok('Lunch deleted.'); this.refresh.bump(); this.router.navigateByUrl('/lunches'); },
        error: (e) => this.toast.error(e),
      });
    });
  }
}
