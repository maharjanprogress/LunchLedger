import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural } from '../../core/format';
import { TabsResponse } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { EmptyComponent } from '../../shared/empty.component';
import { DayPipe, RsPipe } from '../../shared/pipes';
import { StatusComponent } from '../../shared/status.component';

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, AvatarComponent, EmptyComponent, StatusComponent, RsPipe, DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      @if (data(); as d) {
        <header class="page-head">
          <div>
            @if (d.totalOwed > 0) { <h1>You owe <span class="amt">{{ d.totalOwed | rs }}</span></h1> }
            @else { <h1>My tabs</h1> }
            <p class="sub">What friends have written down for you in their khata. Read-only: they record payments.</p>
          </div>
        </header>
        <section class="sheet ruled">
          @for (t of d.tabs; track t.tabId) {
            <a class="ruled-row" [routerLink]="['/tabs', t.tabId]">
              <ll-avatar [name]="t.owner.fullName" [id]="t.owner.id" [src]="t.owner.avatarUrl" [size]="32" />
              <span class="who"><b>{{ t.owner.fullName }}</b><span>listed as “{{ t.listedAs }}” · {{ t.totals.unpaidCount ? plural(t.totals.unpaidCount, 'unpaid lunch', 'unpaid lunches') : 'nothing unpaid' }}@if (t.totals.lastLunchDate) { · last lunch {{ t.totals.lastLunchDate | day: 'rel' }} }</span></span>
              <span class="fig">@if (t.totals.balance !== 0) { <span class="amt">{{ (t.totals.balance < 0 ? -t.totals.balance : t.totals.balance) | rs }}</span> }</span>
              <span class="st">
                @if (t.totals.balance > 0) { <ll-status status="PENDING" label="You owe" /> }
                @else if (t.totals.balance < 0) { <ll-status status="CREDIT" label="Your credit" /> }
                @else { <ll-status status="CLEAR" /> }
              </span>
            </a>
          } @empty {
            <ll-empty icon="receipt_long" title="No tabs yet" text="When a friend links you to an entry in their khata, what you owe them shows up here.">
              <a mat-stroked-button routerLink="/friends">Go to Friends</a>
            </ll-empty>
          }
        </section>
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `.ruled-row { grid-template-columns: 32px minmax(0, 1fr) auto 110px; } .st { text-align: right; } @media (max-width: 560px) { .ruled-row { grid-template-columns: 32px minmax(0, 1fr) auto; } .st { display: none; } }`,
})
export class TabsPage {
  protected plural = plural;
  protected data = signal<TabsResponse | null>(null);
  constructor() {
    const toast = inject(Toast);
    inject(Api).tabs().subscribe({ next: (d) => this.data.set(d), error: (e) => { this.data.set({ totalOwed: 0, tabs: [] }); toast.error(e); } });
  }
}
