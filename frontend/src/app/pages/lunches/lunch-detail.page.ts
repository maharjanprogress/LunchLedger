import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural } from '../../core/format';
import { LunchDetail } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { ChuktaComponent } from '../../shared/chukta.component';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { DayPipe, RsPipe } from '../../shared/pipes';
import { StatusComponent } from '../../shared/status.component';
import { StampComponent } from '../../shared/stamp.component';

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, AvatarComponent, ChuktaComponent, EmptyComponent, StatusComponent, StampComponent, RsPipe, DayPipe],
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

        <section class="sheet ruled">
          @for (p of l.participants; track p.colleagueId) {
            <div class="person" [class.done]="p.status === 'PAID'">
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
                @if (p.status === 'PAID') { <ll-chukta [showStamp]="false" /> }
                </div>
                <div class="st">
                  @if (p.status === 'PARTIAL') { <ll-status status="PARTIAL" [label]="'Part paid · ' + (p.amount - p.paidAmount | rs) + ' left'" /> }
                  @else if (p.status === 'PENDING') { <ll-status status="PENDING" /> }
                  @else if (p.status === 'SELF') { <ll-status status="SELF" label="Your own food" /> }
                  @else if (p.status === 'PAID') { <ll-stamp /><span class="sr-only">Paid</span> }
                </div>
              </div>
            </div>
          }
        </section>
        <p class="hint">Payments settle each person's oldest lunches first, so a lunch is crossed off once their payments reach it.</p>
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
    .hint { color: var(--ink-3); font-size: var(--t-sm); margin-top: 12px; }
    @media (max-width: 720px) {
      .person { gap: 16px; padding: 12px 14px 12px 12px; --chukta-left: 56px; }
      .lines li { grid-template-columns: minmax(0, 1fr) auto; }
      .lines li span:nth-child(2) { display: none; }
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
