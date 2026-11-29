import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { fmtLong, fmtMonth, monthBounds, plural, shiftMonth, todayIso } from '../../core/format';
import { LunchSummary, RestaurantSummary } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { EmptyComponent } from '../../shared/empty.component';
import { RsPipe } from '../../shared/pipes';
import { StatusComponent } from '../../shared/status.component';
import { ChuktaComponent } from '../../shared/chukta.component';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatIconModule, MatProgressSpinnerModule, MatSelectModule, EmptyComponent, StatusComponent, ChuktaComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-head">
        <div>
          <h1>Lunches</h1>
          <p class="sub">{{ monthName() }}: {{ total() | rs }} across {{ plural(list()?.length ?? 0, 'lunch', 'lunches') }}@if (outstanding() > 0) { · {{ outstanding() | rs }} still to collect }</p>
        </div>
        <a mat-flat-button routerLink="/lunches/new"><mat-icon>add</mat-icon>Record lunch</a>
      </header>

      <div class="toolbar">
        <div class="month-nav" role="group" aria-label="Month">
          <button mat-icon-button (click)="shift(-1)" aria-label="Previous month"><mat-icon>chevron_left</mat-icon></button>
          <span>{{ monthName() }}</span>
          <button mat-icon-button (click)="shift(1)" [disabled]="isCurrentMonth()" aria-label="Next month"><mat-icon>chevron_right</mat-icon></button>
        </div>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Restaurant</mat-label>
          <mat-select [ngModel]="restaurantId()" (ngModelChange)="restaurantId.set($event); load()">
            <mat-option [value]="null">All restaurants</mat-option>
            @for (r of restaurants(); track r.id) { <mat-option [value]="r.id">{{ r.name }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </div>

      @if (list(); as lunches) {
        @if (lunches.length) {
          <section class="sheet">
            @for (g of groups(); track g.date) {
              <h2 class="day">{{ g.label }}</h2>
              @for (l of g.items; track l.id) {
                <a class="lunch" [class.done]="l.status === 'SETTLED'" [routerLink]="['/lunches', l.id]">
                  <span class="main"><b>{{ l.restaurantName }}</b><span>{{ plural(l.participantCount, 'person', 'people') }} · {{ plural(l.itemCount, 'item') }}@if (l.note) { · {{ l.note }} }</span></span>
                  <span class="fig">
                    <span class="amt">{{ l.total | rs }}</span>
                    @if (l.status === 'SETTLED') { <ll-status status="SETTLED" /> }
                    @else { <ll-status [status]="l.status" [label]="(l.outstanding | rs) + ' to collect'" /> }
                  </span>
                  <mat-icon class="chev" aria-hidden="true">chevron_right</mat-icon>
                  @if (l.status === 'SETTLED') { <ll-chukta [showStamp]="false" /> }
                </a>
              }
            }
          </section>
        } @else {
          <section class="sheet">
            <ll-empty icon="lunch_dining" [title]="'No lunches in ' + monthName()" text="Record one and it'll be written here.">
              <a mat-stroked-button routerLink="/lunches/new">Record lunch</a>
            </ll-empty>
          </section>
        }
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .day { font-size: var(--t-sm); font-weight: 600; color: var(--ink-2); padding: 14px 20px 6px; border-bottom: 1px solid var(--rule-soft); background: var(--paper-2); }
    .day:first-child { border-radius: var(--radius) var(--radius) 0 0; }
    .lunch { display: grid; grid-template-columns: minmax(0, 1fr) auto 24px; gap: 16px; align-items: center; padding: 12px 12px 12px 20px; border-bottom: 1px solid var(--rule-soft); color: inherit; text-decoration: none; }
    .lunch { position: relative; --chukta-left: 20px; --chukta-right: 150px; }
    .lunch:hover { background: var(--paper-2); }
    .lunch.done .main b, .lunch.done .amt { color: var(--ink-3); }
    .main { display: grid; min-width: 0; }
    .main b { font-weight: 600; }
    .main span { font-size: var(--t-sm); color: var(--ink-2); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .fig { display: grid; justify-items: end; }
    .chev { color: var(--ink-3); }
  `,
})
export class LunchesPage {
  private api = inject(Api);
  private toast = inject(Toast);
  protected plural = plural;

  protected month = signal(monthBounds(todayIso()).from);
  protected restaurantId = signal<number | null>(null);
  protected list = signal<LunchSummary[] | null>(null);
  protected restaurants = signal<RestaurantSummary[]>([]);

  protected monthName = computed(() => fmtMonth(this.month()));
  protected isCurrentMonth = computed(() => this.month() === monthBounds(todayIso()).from);
  protected total = computed(() => (this.list() ?? []).reduce((s, l) => s + l.total, 0));
  protected outstanding = computed(() => (this.list() ?? []).reduce((s, l) => s + l.outstanding, 0));
  protected groups = computed(() => {
    const out: { date: string; label: string; items: LunchSummary[] }[] = [];
    for (const l of this.list() ?? []) {
      const last = out[out.length - 1];
      if (last && last.date === l.lunchDate) last.items.push(l);
      else out.push({ date: l.lunchDate, label: fmtLong(l.lunchDate), items: [l] });
    }
    return out;
  });

  constructor() {
    this.api.restaurants().subscribe((r) => this.restaurants.set(r));
    this.load();
  }

  shift(n: number): void {
    this.month.set(shiftMonth(this.month(), n));
    this.load();
  }

  load(): void {
    this.list.set(null);
    const { from, to } = monthBounds(this.month());
    this.api.lunches(from, to, this.restaurantId()).subscribe({ next: (l) => this.list.set(l), error: (e) => { this.list.set([]); this.toast.error(e); } });
  }
}
