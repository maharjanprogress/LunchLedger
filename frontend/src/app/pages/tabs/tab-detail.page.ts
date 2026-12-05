import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { TabDetail } from '../../core/models';
import { AvatarComponent } from '../../shared/avatar.component';
import { EmptyComponent } from '../../shared/empty.component';
import { LedgerComponent } from '../../shared/ledger.component';
import { RsPipe } from '../../shared/pipes';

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
        </header>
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
        <p class="hint">Paid them? Let {{ d.tab.owner.fullName.split(' ')[0] }} know so they can record it.</p>
      } @else if (missing()) {
        <ll-empty icon="search_off" title="This tab isn't available" text="The link may have been removed." />
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `.back { margin: -8px 0 8px -12px; } .id { display: flex; gap: 16px; align-items: flex-start; } .strip { margin: 0 0 20px; } .hint { color: var(--ink-3); font-size: var(--t-sm); margin-top: 12px; }`,
})
export class TabDetailPage implements OnInit {
  private api = inject(Api);
  readonly id = input.required<string>();
  protected data = signal<TabDetail | null>(null);
  protected missing = signal(false);
  ngOnInit(): void {
    this.api.tab(+this.id()).subscribe({ next: (d) => this.data.set(d), error: () => this.missing.set(true) });
  }
}
