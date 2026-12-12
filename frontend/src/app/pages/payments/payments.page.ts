import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { METHOD_SHORT, fmtMonth, monthBounds, plural, shiftMonth, todayIso } from '../../core/format';
import { Colleague, Payment } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { openPaymentDialog, paymentToast } from '../../shared/payment.dialog';
import { DayPipe, RsPipe } from '../../shared/pipes';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatIconModule, MatMenuModule, MatProgressSpinnerModule, MatSelectModule, AvatarComponent, EmptyComponent, RsPipe, DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-head">
        <div><h1>Payments</h1><p class="sub">{{ monthName() }}: collected {{ total() | rs }} in {{ plural(list()?.length ?? 0, 'payment') }}</p></div>
        <button mat-flat-button (click)="add()"><mat-icon>payments</mat-icon>Record payment</button>
      </header>
      <div class="toolbar">
        <div class="month-nav" role="group" aria-label="Month">
          <button mat-icon-button (click)="shift(-1)" aria-label="Previous month"><mat-icon>chevron_left</mat-icon></button>
          <span>{{ monthName() }}</span>
          <button mat-icon-button (click)="shift(1)" [disabled]="isCurrentMonth()" aria-label="Next month"><mat-icon>chevron_right</mat-icon></button>
        </div>
        <mat-form-field>
          <mat-label>From colleague</mat-label>
          <mat-select [ngModel]="colleagueId()" (ngModelChange)="colleagueId.set($event); load()">
            <mat-option [value]="null">Anyone</mat-option>
            @for (c of people(); track c.id) { <mat-option [value]="c.id">{{ c.name }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </div>
      @if (list(); as payments) {
        <section class="sheet ruled">
          @for (p of payments; track p.id) {
            <div class="ruled-row pay">
              <ll-avatar [name]="p.colleagueName" [id]="p.colleagueId" [size]="32" />
              <a class="who" [routerLink]="['/colleagues', p.colleagueId]">
                <b>{{ p.colleagueName }}</b>
                <span>{{ p.paidOn | day }} · {{ method(p) }}@if (p.source === 'GMAIL') { · from email }@if (p.note) { · {{ p.note }} }</span>
              </a>
              <span class="fig paid num">{{ p.amount | rs }}</span>
              <button mat-icon-button [matMenuTriggerFor]="m" [attr.aria-label]="'Actions for payment from ' + p.colleagueName"><mat-icon>more_vert</mat-icon></button>
              <mat-menu #m="matMenu">
                <button mat-menu-item (click)="edit(p)"><mat-icon>edit</mat-icon>Edit</button>
                <button mat-menu-item (click)="remove(p)"><mat-icon>delete</mat-icon>Delete</button>
              </mat-menu>
            </div>
          } @empty {
            <ll-empty icon="payments" [title]="'No payments in ' + monthName()" text="When a colleague pays you back, record it and their oldest lunches get crossed off." />
          }
        </section>
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .pay { grid-template-columns: 32px minmax(0, 1fr) auto 40px; padding-right: 8px; }
    .pay .who { color: inherit; text-decoration: none; }
    .pay .who:hover b { color: var(--ballpoint); text-decoration: underline; }
    .paid { color: var(--ok); font-weight: 600; }
  `,
})
export class PaymentsPage {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private refresh = inject(RefreshService);
  protected plural = plural;
  protected month = signal(monthBounds(todayIso()).from);
  protected colleagueId = signal<number | null>(null);
  protected list = signal<Payment[] | null>(null);
  protected people = signal<Colleague[]>([]);
  protected monthName = computed(() => fmtMonth(this.month()));
  protected isCurrentMonth = computed(() => this.month() === monthBounds(todayIso()).from);
  protected total = computed(() => (this.list() ?? []).reduce((s, p) => s + p.amount, 0));

  constructor() {
    this.api.colleagues(true).subscribe((c) => this.people.set(c.filter((x) => !x.self)));
    this.load();
  }

  shift(n: number): void { this.month.set(shiftMonth(this.month(), n)); this.load(); }

  load(): void {
    this.list.set(null);
    const { from, to } = monthBounds(this.month());
    this.api.payments(from, to, this.colleagueId()).subscribe({ next: (p) => this.list.set(p), error: (e) => { this.list.set([]); this.toast.error(e); } });
  }

  protected method(p: Payment): string { return METHOD_SHORT[p.method]; }

  add(): void {
    openPaymentDialog(this.dialog, { colleagueId: this.colleagueId() ?? undefined }).subscribe((p) => {
      if (!p) return;
      this.toast.ok(paymentToast(p));
      this.refresh.bump();
      this.load();
    });
  }

  edit(p: Payment): void {
    openPaymentDialog(this.dialog, { payment: p }).subscribe((x) => { if (x) { this.toast.ok('Payment updated.'); this.load(); } });
  }

  remove(p: Payment): void {
    confirm(this.dialog, { title: 'Delete this payment?', message: `${p.colleagueName}'s balance goes back up and their lunches are re-checked.`, confirm: 'Delete', danger: true })
      .subscribe((ok) => ok && this.api.deletePayment(p.id).subscribe({ next: () => { this.toast.ok('Payment deleted.'); this.load(); }, error: (e) => this.toast.error(e) }));
  }
}
