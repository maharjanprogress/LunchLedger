import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { Observable, forkJoin, of } from 'rxjs';
import { Api } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { addDays, fmtLong, plural } from '../../core/format';
import { Colleague, Dashboard, LunchDetail, Report } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { BarChartComponent } from '../../shared/bar-chart.component';
import { ChuktaComponent } from '../../shared/chukta.component';
import { EmptyComponent } from '../../shared/empty.component';
import { openPaymentDialog, paymentToast } from '../../shared/payment.dialog';
import { DayPipe, RsPipe } from '../../shared/pipes';
import { StatusComponent } from '../../shared/status.component';

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, MatTooltipModule, AvatarComponent, BarChartComponent, ChuktaComponent, EmptyComponent, StatusComponent, RsPipe, DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.scss',
})
export class DashboardPage {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private refresh = inject(RefreshService);
  protected auth = inject(AuthService);
  protected plural = plural;

  protected data = signal<Dashboard | null>(null);
  protected chart = signal<Report | null>(null);
  protected colleagues = signal<Colleague[]>([]);
  protected restaurantsCount = signal(0);
  protected today = signal<LunchDetail | null>(null);
  protected failed = signal(false);
  /** Colleagues whose strike should draw itself (just settled from this page). */
  protected justSettled = signal<number[]>([]);

  protected readonly dateLine = computed(() => (this.data() ? fmtLong(this.data()!.today) : ''));
  protected readonly firstRun = computed(() => !!this.data() && this.data()!.recentLunches.length === 0);
  protected readonly colleagueCount = computed(() => this.colleagues().filter((c) => !c.self).length);
  protected readonly owingLine = computed(() => {
    const d = this.data();
    if (!d) return '';
    return `${plural(d.pendingPayments, 'unpaid lunch share', 'unpaid lunch shares')} across ${plural(d.colleaguesOwing, 'person', 'people')}`;
  });
  /** Colleagues who ate in the last week and owe nothing now: crossed off in the khata. */
  protected readonly settled = computed(() => {
    const d = this.data();
    if (!d) return [];
    const since = addDays(d.today, -7);
    return this.colleagues().filter((c) => !c.self && !c.archived && c.totals.totalOwed > 0 && c.totals.balance <= 0
      && !!c.totals.lastLunchDate && c.totals.lastLunchDate >= since);
  });

  constructor() {
    this.load();
  }

  load(after?: () => void): void {
    this.failed.set(false);
    forkJoin({ d: this.api.dashboard(), r: this.api.report('DAILY'), c: this.api.colleagues(), rs: this.api.restaurants() }).subscribe({
      next: ({ d, r, c, rs }) => {
        this.data.set(d);
        this.chart.set(r);
        this.colleagues.set(c);
        this.restaurantsCount.set(rs.filter((x) => !x.archived).length);
        const todays = d.recentLunches.find((l) => l.lunchDate === d.today);
        const today$: Observable<LunchDetail | null> = todays ? this.api.lunch(todays.id) : of(null);
        today$.subscribe((l) => this.today.set(l));
        after?.();
      },
      error: (e) => { this.failed.set(true); this.toast.error(e); },
    });
  }

  recordPayment(colleagueId?: number): void {
    const before = new Set(this.settled().map((c) => c.id));
    openPaymentDialog(this.dialog, { colleagueId }).subscribe((p) => {
      if (!p) return;
      this.refresh.bump();
      this.load(() => {
        const fresh = this.settled().filter((c) => !before.has(c.id)).map((c) => c.id);
        this.justSettled.set(fresh);
        this.toast.ok(fresh.length ? `${paymentToast(p)} ${p.colleagueName.split(' ')[0]} is all settled. Chukta!` : paymentToast(p));
      });
    });
  }

  protected monthLabel(iso: string): string {
    return new Intl.DateTimeFormat('en-GB', { month: 'long' }).format(new Date(iso + 'T00:00:00'));
  }

  protected firstName(): string {
    return this.auth.user()?.fullName.split(' ')[0] ?? '';
  }

  protected items(p: LunchDetail['participants'][number]): string {
    return p.items.map((i) => (i.quantity > 1 ? `${i.itemName} ×${i.quantity}` : i.itemName)).join(', ');
  }
}
