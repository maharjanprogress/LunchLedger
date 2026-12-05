import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { dateFromIso, isoFromPicker, plural, rs, todayIso } from '../../core/format';
import { ColleagueSpend, Period, Report } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { BarChartComponent } from '../../shared/bar-chart.component';
import { EmptyComponent } from '../../shared/empty.component';
import { DayPipe, RsPipe } from '../../shared/pipes';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatButtonToggleModule, MatDatepickerModule, MatFormFieldModule, MatIconModule, MatInputModule, MatProgressSpinnerModule, AvatarComponent, BarChartComponent, EmptyComponent, RsPipe, DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-head">
        <div><h1>Reports</h1><p class="sub">Lunch spending by day, week (Sunday to Saturday) or month.</p></div>
      </header>

      <div class="toolbar">
        <mat-button-toggle-group [value]="period()" (change)="setPeriod($event.value)" aria-label="Group by">
          <mat-button-toggle value="DAILY">Daily</mat-button-toggle>
          <mat-button-toggle value="WEEKLY">Weekly</mat-button-toggle>
          <mat-button-toggle value="MONTHLY">Monthly</mat-button-toggle>
        </mat-button-toggle-group>
        <mat-form-field class="range">
          <mat-label>Date range</mat-label>
          <mat-date-range-input [rangePicker]="rp" [max]="maxDate">
            <input matStartDate placeholder="From" [ngModel]="from()" (ngModelChange)="from.set($event); userRange.set(true)">
            <input matEndDate placeholder="To" [ngModel]="to()" (ngModelChange)="to.set($event); userRange.set(true); $event && load()">
          </mat-date-range-input>
          <mat-datepicker-toggle matIconSuffix [for]="rp" />
          <mat-date-range-picker #rp />
        </mat-form-field>
        @if (userRange()) { <button mat-button (click)="resetRange()">Reset range</button> }
      </div>

      @if (view(); as r) {
        <dl class="strip">
          <div><dt>Total spent</dt><dd>{{ r.totals.total | rs }}</dd></div>
          <div><dt>Colleagues' share</dt><dd>{{ r.totals.total - r.totals.ownShare | rs }}</dd></div>
          <div><dt>Your own food</dt><dd>{{ r.totals.ownShare | rs }}</dd></div>
          <div><dt>Collected</dt><dd>{{ r.totals.collected | rs }}</dd></div>
          <div><dt>Lunches</dt><dd>{{ r.totals.lunchCount }}</dd></div>
        </dl>

        <section class="sheet">
          <div class="sheet-head">
            <h2>{{ r.from | day }} to {{ r.to | day }}</h2>
            <button mat-button (click)="asTable.set(!asTable())"><mat-icon>{{ asTable() ? 'bar_chart' : 'table_rows' }}</mat-icon>{{ asTable() ? 'Show chart' : 'Show table' }}</button>
          </div>
          <div class="sheet-body">
            @if (asTable()) {
              <div class="table-wrap">
                <table>
                  <thead><tr><th scope="col">Period</th><th scope="col" class="r">Lunches</th><th scope="col" class="r">Colleagues</th><th scope="col" class="r">Me</th><th scope="col" class="r">Total</th><th scope="col" class="r">Collected</th></tr></thead>
                  <tbody>
                    @for (b of r.buckets; track b.start) {
                      <tr [class.zero]="b.total === 0 && b.collected === 0">
                        <th scope="row">{{ b.label }}</th><td class="r num">{{ b.lunchCount }}</td>
                        <td class="r num">{{ b.total - b.ownShare | rs }}</td><td class="r num">{{ b.ownShare | rs }}</td>
                        <td class="r num strong">{{ b.total | rs }}</td><td class="r num">{{ b.collected | rs }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            } @else {
              <ll-bar-chart [buckets]="r.buckets" [height]="280" />
            }
          </div>
        </section>

        <section class="sheet">
          <div class="sheet-head"><h2>Who ate what</h2><span class="small muted">same range · tab handovers counted on their date</span></div>
          @if (r.byColleague.length) {
            <ul class="people">
              @for (c of r.byColleague; track c.colleagueId) {
                <li>
                  <ll-avatar [name]="c.name" [id]="c.colleagueId" [self]="c.self" [size]="28" />
                  <span class="name">
                    <a [routerLink]="['/colleagues', c.colleagueId]">{{ c.self ? 'Me' : c.name }}</a>
                    @if (c.takenOver > 0 || c.handedOver > 0) { <small>{{ handoverNote(c) }}</small> }
                  </span>
                  <span class="bar" aria-hidden="true"><i [style.width.%]="share(c.total)"></i></span>
                  <span class="small muted num">{{ plural(c.lunchCount, 'lunch', 'lunches') }}</span>
                  <span class="amt">{{ c.total | rs }}</span>
                </li>
              }
            </ul>
          } @else {
            <ll-empty icon="insights" title="No lunches in this range" />
          }
        </section>
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .range { width: 280px !important; }
    .strip { margin: 0 0 20px; }
    .sheet + .sheet { margin-top: 16px; }
    .table-wrap { overflow-x: auto; }
    table { width: 100%; border-collapse: collapse; font-size: var(--t-sm); }
    th, td { padding: 8px 10px; border-bottom: 1px solid var(--rule-soft); text-align: left; white-space: nowrap; }
    thead th { color: var(--ink-2); font-weight: 500; border-bottom-color: var(--rule); }
    tbody th { font-weight: 500; }
    .r { text-align: right; }
    .strong { color: var(--ballpoint); font-weight: 600; }
    tr.zero td, tr.zero th { color: var(--ink-3); }
    .people { list-style: none; margin: 0; padding: 4px 0; }
    .people li { display: grid; grid-template-columns: 28px 160px minmax(0, 1fr) 90px 110px; gap: 14px; align-items: center; padding: 8px 20px; }
    .people .name { display: grid; min-width: 0; }
    .people a { color: var(--ink); text-decoration: none; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .people small { font-size: 12px; line-height: 1.3; color: var(--ink-2); }
    .people a:hover { color: var(--ballpoint); text-decoration: underline; }
    .bar { height: 8px; background: var(--rule-soft); border-radius: 4px; overflow: hidden; }
    .bar i { display: block; height: 100%; background: var(--series-others); border-radius: 0 4px 4px 0; }
    .people .amt { text-align: right; }
    @media (max-width: 640px) { .people li { grid-template-columns: 28px minmax(0, 1fr) auto; } .bar, .people li .muted { display: none; } .range { width: 100% !important; } }
  `,
})
export class ReportsPage {
  private api = inject(Api);
  private toast = inject(Toast);
  protected plural = plural;
  protected maxDate = dateFromIso(todayIso());
  protected period = signal<Period>('WEEKLY');
  protected from = signal<Date | null>(null);
  protected to = signal<Date | null>(null);
  protected report = signal<Report | null>(null);
  protected userRange = signal(false);
  /** The default window starts at the first period with any activity, so the chart isn't mostly empty. */
  protected view = computed<Report | null>(() => {
    const r = this.report();
    if (!r || this.userRange()) return r;
    const first = r.buckets.findIndex((b) => b.total > 0 || b.collected > 0);
    if (first <= 0) return r;
    const buckets = r.buckets.slice(Math.max(0, first - 1));
    return { ...r, from: buckets[0].start, buckets };
  });
  protected asTable = signal(false);
  private maxSpend = computed(() => Math.max(1, ...(this.report()?.byColleague ?? []).map((c) => c.total)));

  constructor() { this.load(); }

  setPeriod(p: Period): void { this.period.set(p); this.load(); }

  resetRange(): void {
    this.userRange.set(false);
    this.load();
  }

  load(): void {
    const custom = this.userRange();
    const f = custom ? this.from() : null, t = custom ? this.to() : null;
    this.api.report(this.period(), f ? isoFromPicker(f) : null, t ? isoFromPicker(t) : null).subscribe({
      next: (r) => {
        this.report.set(r);
        const v = this.view();
        // Show the range actually applied in the field.
        if (!custom && v) { this.from.set(dateFromIso(v.from)); this.to.set(dateFromIso(v.to)); }
      },
      error: (e) => this.toast.error(e),
    });
  }

  protected share(v: number): number { return (Math.max(0, v) / this.maxSpend()) * 100; }

  /** "+Rs. 50.00 took over" / "−Rs. 90.00 taken over": how handovers changed what they ate. */
  protected handoverNote(c: ColleagueSpend): string {
    const bits: string[] = [];
    if (c.takenOver > 0) bits.push(`+${rs(c.takenOver)} took over`);
    if (c.handedOver > 0) bits.push(`${rs(-c.handedOver)} taken over`);
    return bits.join(' · ');
  }
}
