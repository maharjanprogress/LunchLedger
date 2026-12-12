import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, PLATFORM_ID, computed, inject, input, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { errorMessage, relTime, rs } from '../../core/format';
import { PayerCheckResponse, TabDetail } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { EmptyComponent } from '../../shared/empty.component';
import { LedgerComponent } from '../../shared/ledger.component';
import { RsPipe } from '../../shared/pipes';
import { openPayQrDialog } from './pay-qr.dialog';

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, AvatarComponent, EmptyComponent, LedgerComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <a mat-button routerLink="/tabs" class="back"><mat-icon>arrow_back</mat-icon>My tabs</a>
      @if (data(); as d) {
        <header class="page-head">
          <div class="id">
            <ll-avatar [name]="d.tab.owner.fullName" [id]="d.tab.owner.id" [src]="d.tab.owner.avatarUrl" [size]="56" />
            <div>
              <h1>Your tab with {{ d.tab.owner.fullName }}</h1>
              <p class="sub">
                @if (d.tab.totals.balance > 0) { You owe <b class="amt">{{ d.tab.totals.balance | rs }}</b>. }
                @else if (d.tab.totals.balance < 0) { You have <b class="amt">{{ -d.tab.totals.balance | rs }}</b> credit. }
                @else { All settled. Chukta! }
                They list you as “{{ d.tab.listedAs }}”.
              </p>
            </div>
          </div>
          @if (d.payTo.qrCodes.length || d.payTo.canCheck) {
            <div class="actions">
              @if (d.payTo.qrCodes.length) {
                @if (d.tab.totals.balance > 0) {
                  <button mat-flat-button (click)="pay(d)"><mat-icon>qr_code_2</mat-icon>Pay with QR</button>
                } @else {
                  <button mat-stroked-button (click)="pay(d)"><mat-icon>qr_code_2</mat-icon>Payment QR</button>
                }
              }
              @if (d.payTo.canCheck) {
                <button mat-stroked-button (click)="check()" [disabled]="checking() || coolingDown()">
                  <mat-icon>refresh</mat-icon>{{ checking() ? 'Checking…' : "I've paid, check now" }}
                </button>
              }
            </div>
          }
        </header>
        @if (checkNote()) { <p class="check-note" role="status">{{ checkNote() }}</p> }
        <dl class="strip">
          <div><dt>You owe</dt><dd>{{ (d.tab.totals.balance > 0 ? d.tab.totals.balance : 0) | rs }}</dd></div>
          <div><dt>Eaten, all time</dt><dd>{{ d.tab.totals.totalOwed | rs }}</dd></div>
          @if (d.tab.totals.takenOver > 0) { <div><dt>Others' tabs you took over</dt><dd>{{ d.tab.totals.takenOver | rs }}</dd></div> }
          @if (d.tab.totals.handedOver > 0) { <div><dt>Covered by others</dt><dd>{{ d.tab.totals.handedOver | rs }}</dd></div> }
          <div><dt>You've paid</dt><dd>{{ d.tab.totals.totalPaid | rs }}</dd></div>
          <div><dt>Unpaid</dt><dd>{{ d.tab.totals.unpaidCount }}</dd></div>
        </dl>
        <section class="sheet">
          <div class="sheet-head"><h2>Their khata page for you</h2><span class="small muted">Read-only</span></div>
          <ll-ledger [ledger]="d.ledger" [linkLunches]="false" [colleagueId]="d.tab.tabId" [selfName]="d.tab.owner.fullName" />
        </section>
        @if (d.payTo.remarkHint) {
          <p class="hint">Paying by bank or wallet? Write “{{ d.payTo.remarkHint }}” in the remarks and {{ d.tab.owner.fullName.split(' ')[0] }}'s LunchLedger records it for you.</p>
        } @else {
          <p class="hint">Paid them? Let {{ d.tab.owner.fullName.split(' ')[0] }} know so they can record it.</p>
        }
      } @else if (missing()) {
        <ll-empty icon="search_off" title="This tab isn't available" text="The link may have been removed." />
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .back { margin: -8px 0 8px -12px; } .id { display: flex; gap: 16px; align-items: flex-start; } .strip { margin: 0 0 20px; }
    .hint { color: var(--ink-3); font-size: var(--t-sm); margin-top: 12px; }
    .check-note { color: var(--ink-2); margin: -8px 0 16px; }
  `,
})
export class TabDetailPage implements OnInit {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private refresh = inject(RefreshService);
  readonly id = input.required<string>();
  protected data = signal<TabDetail | null>(null);
  protected missing = signal(false);
  protected checking = signal(false);
  protected checkNote = signal<string | null>(null);
  private availableAt = signal<string | null>(null);
  private now = signal(Date.now());
  protected coolingDown = computed(() => {
    const at = this.availableAt();
    return !!at && Date.parse(at) > this.now();
  });

  constructor() {
    if (isPlatformBrowser(inject(PLATFORM_ID))) {
      const timer = setInterval(() => this.now.set(Date.now()), 5000);
      inject(DestroyRef).onDestroy(() => clearInterval(timer));
    }
  }

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.api.tab(+this.id()).subscribe({
      next: (d) => {
        this.data.set(d);
        this.now.set(Date.now());
        // Keep the later cooldown: a reload right after a check may not show it yet.
        const at = d.payTo.checkAvailableAt;
        if (at && (!this.availableAt() || Date.parse(at) > Date.parse(this.availableAt()!))) this.availableAt.set(at);
      },
      error: () => this.missing.set(true),
    });
  }

  pay(d: TabDetail): void {
    openPayQrDialog(this.dialog, { ownerName: d.tab.owner.fullName, balance: d.tab.totals.balance, payTo: d.payTo })
      .subscribe((r) => { if (r === 'check') this.check(); });
  }

  check(): void {
    if (this.coolingDown()) {
      this.checkNote.set(`Their email was checked moments ago. You can check again ${relTime(this.availableAt(), this.now())}.`);
      return;
    }
    this.checking.set(true);
    this.checkNote.set(null);
    this.api.checkPayment(+this.id()).subscribe({
      next: (r) => {
        this.checking.set(false);
        this.availableAt.set(r.checkAvailableAt ?? null);
        this.now.set(Date.now());
        this.checkNote.set(this.describe(r));
        if (r.outcome === 'RECORDED') { this.load(); this.refresh.bump(); }
      },
      error: (e) => { this.checking.set(false); this.checkNote.set(errorMessage(e)); this.load(); },
    });
  }

  private describe(r: PayerCheckResponse): string {
    const owner = this.data()?.tab.owner.fullName.split(' ')[0] ?? 'They';
    switch (r.outcome) {
      case 'RECORDED': return `Found it: your payment of ${rs(r.amount)} is recorded. Thanks!`;
      case 'PENDING_REVIEW': return `Found an alert${r.amount ? ' for ' + rs(r.amount) : ''}. ${owner} will confirm it soon.`;
      default: return 'No new payment alert yet. Bank emails can take a few minutes; try again in a little while.';
    }
  }
}
