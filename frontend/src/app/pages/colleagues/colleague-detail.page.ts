import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural, rs } from '../../core/format';
import { ColleagueLedger, Friend } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { openColleagueDialog } from '../../shared/colleague.dialog';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { handoverToast, openHandoverDialog } from '../../shared/handover.dialog';
import { LedgerComponent } from '../../shared/ledger.component';
import { openPaymentDialog, paymentToast } from '../../shared/payment.dialog';
import { RsPipe } from '../../shared/pipes';

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule, MatMenuModule, MatProgressSpinnerModule, AvatarComponent, EmptyComponent, LedgerComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <a mat-button routerLink="/colleagues" class="back"><mat-icon>arrow_back</mat-icon>Colleagues</a>
      @if (data(); as d) {
        @let c = d.colleague;
        <header class="page-head">
          <div class="id">
            <ll-avatar [name]="c.name" [id]="c.id" [self]="c.self" [src]="c.linkedUser?.avatarUrl" [size]="56" />
            <div>
              <h1>{{ c.self ? 'Me' : c.name }}</h1>
              <p class="sub">
                @if (c.self) { Your own food: counted in totals, never owed. }
                @else if (c.totals.balance > 0) { Owes you <b class="amt">{{ c.totals.balance | rs }}</b> }
                @else if (c.totals.balance < 0) { Has <b class="amt">{{ -c.totals.balance | rs }}</b> credit with you }
                @else { All settled. Chukta! }
              </p>
              <p class="tags">
                @if (c.regular && !c.self) { <span><mat-icon>star</mat-icon>Regular</span> }
                @if (c.linkedUser) { <span><mat-icon>link</mat-icon>Linked to &#64;{{ c.linkedUser.username }} · they can see this page</span> }
                @if (c.archived) { <span><mat-icon>archive</mat-icon>Archived</span> }
                @if (c.notes) { <span><mat-icon>sticky_note_2</mat-icon>{{ c.notes }}</span> }
              </p>
            </div>
          </div>
          <div class="actions">
            @if (!c.self) {
              <button mat-flat-button (click)="pay()"><mat-icon>payments</mat-icon>Record payment</button>
              @if (c.totals.balance > 0) {
                <button mat-stroked-button (click)="handOver()"><mat-icon>handshake</mat-icon>Hand over tab</button>
              }
            }
            <button mat-stroked-button (click)="edit()"><mat-icon>edit</mat-icon>Edit</button>
            @if (!c.self) {
              <button mat-icon-button [matMenuTriggerFor]="more" aria-label="More actions"><mat-icon>more_vert</mat-icon></button>
              <mat-menu #more="matMenu">
                @if (c.linkedUser) {
                  <button mat-menu-item (click)="unlink()"><mat-icon>link_off</mat-icon>Unlink &#64;{{ c.linkedUser.username }}</button>
                } @else {
                  <button mat-menu-item [matMenuTriggerFor]="friendsMenu"><mat-icon>link</mat-icon>Link to a friend</button>
                }
                @if (c.archived) {
                  <button mat-menu-item (click)="restore()"><mat-icon>unarchive</mat-icon>Restore</button>
                } @else {
                  <button mat-menu-item (click)="archive()"><mat-icon>archive</mat-icon>Remove (archive)</button>
                }
              </mat-menu>
              <mat-menu #friendsMenu="matMenu">
                @for (f of linkable(); track f.user.id) {
                  <button mat-menu-item (click)="link(f)">{{ f.user.fullName }} <span class="muted">&#64;{{ f.user.username }}</span></button>
                } @empty {
                  <a mat-menu-item routerLink="/friends"><mat-icon>person_search</mat-icon>Find friends first</a>
                }
              </mat-menu>
            }
          </div>
        </header>

        <dl class="strip">
          @if (c.self) {
            <div><dt>You've eaten</dt><dd>{{ c.totals.totalOwed | rs }}</dd></div>
            @if (c.totals.takenOver > 0) { <div><dt>Others' tabs you covered</dt><dd>{{ c.totals.takenOver | rs }}</dd></div> }
            <div><dt>Last lunch</dt><dd>{{ lastLunch() }}</dd></div>
          } @else {
            <div><dt>Balance</dt><dd>{{ c.totals.balance | rs }}</dd></div>
            <div><dt>Eaten, all time</dt><dd>{{ c.totals.totalOwed | rs }}</dd></div>
            @if (c.totals.takenOver > 0) { <div><dt>Took over</dt><dd>{{ c.totals.takenOver | rs }}</dd></div> }
            @if (c.totals.handedOver > 0) { <div><dt>Taken over by others</dt><dd>{{ c.totals.handedOver | rs }}</dd></div> }
            <div><dt>Paid you</dt><dd>{{ c.totals.totalPaid | rs }}</dd></div>
            <div><dt>Unpaid</dt><dd>{{ c.totals.unpaidCount }}</dd></div>
          }
        </dl>

        <section class="sheet">
          <div class="sheet-head"><h2>{{ c.self ? 'What you had' : 'Khata page' }}</h2><span class="small muted">{{ plural(d.ledger.entries.length, 'entry', 'entries') }}</span></div>
          <ll-ledger [ledger]="d.ledger" [self]="c.self" [colleagueId]="c.id" [animateIds]="justSettled()"
                     [manage]="true" (editHandover)="editHandover($event)" (deleteHandover)="deleteHandover($event)" />
        </section>
      } @else if (missing()) {
        <ll-empty icon="search_off" title="That colleague isn't in your khata" />
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .back { margin: -8px 0 8px -12px; }
    .id { display: flex; gap: 16px; align-items: flex-start; }
    .sub b { font-size: inherit; }
    .tags { display: flex; flex-wrap: wrap; gap: 6px 14px; margin-top: 6px; font-size: var(--t-sm); color: var(--ink-2); }
    .tags span { display: inline-flex; align-items: center; gap: 4px; }
    .tags mat-icon { width: 16px; height: 16px; font-size: 16px; color: var(--ink-3); }
    .strip { margin: 0 0 20px; }
  `,
})
export class ColleagueDetailPage implements OnInit {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private router = inject(Router);
  private refresh = inject(RefreshService);
  protected plural = plural;

  readonly id = input.required<string>();
  protected data = signal<ColleagueLedger | null>(null);
  protected missing = signal(false);
  protected friends = signal<Friend[]>([]);
  protected justSettled = signal<number[]>([]);

  ngOnInit(): void {
    this.load();
    this.api.friends().subscribe((f) => this.friends.set(f));
  }

  load(after?: (d: ColleagueLedger) => void): void {
    this.api.colleague(+this.id()).subscribe({
      next: (d) => { this.data.set(d); after?.(d); },
      error: () => this.missing.set(true),
    });
  }

  protected linkable(): Friend[] {
    return this.friends().filter((f) => !f.myColleague);
  }

  protected lastLunch(): string {
    const d = this.data()?.colleague.totals.lastLunchDate;
    return d ? new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(d + 'T00:00:00')) : '—';
  }

  pay(): void {
    const before = new Set(this.paidIds());
    openPaymentDialog(this.dialog, { colleagueId: this.data()!.colleague.id }).subscribe((p) => {
      if (!p) return;
      this.refresh.bump();
      this.load(() => {
        const fresh = this.paidIds().filter((id) => !before.has(id));
        this.justSettled.set(fresh);
        this.toast.ok(fresh.length ? `${paymentToast(p)} ${plural(fresh.length, 'lunch', 'lunches')} crossed off.` : paymentToast(p));
      });
    });
  }

  handOver(): void {
    openHandoverDialog(this.dialog, { fromColleagueId: this.data()!.colleague.id }).subscribe((h) => {
      if (!h) return;
      this.refresh.bump();
      this.toast.ok(handoverToast(h));
      this.load();
    });
  }

  editHandover(id: number): void {
    this.api.handover(id).subscribe({
      next: (h) => openHandoverDialog(this.dialog, { fromColleagueId: h.fromColleagueId, handover: h }).subscribe((saved) => {
        if (!saved) return;
        this.refresh.bump();
        this.toast.ok('Handover updated.');
        this.load();
      }),
      error: (e) => this.toast.error(e),
    });
  }

  deleteHandover(id: number): void {
    const entry = this.data()?.ledger.entries.find((e) => e.handover?.handoverId === id);
    const from = entry?.handover?.fromName ?? 'that colleague';
    confirm(this.dialog, {
      title: 'Delete this handover?',
      message: `${rs(entry?.handover?.total ?? 0)} goes back onto ${from}’s tab, and off everyone who took a part.`,
      confirm: 'Delete', danger: true,
    }).subscribe((ok) => ok && this.api.deleteHandover(id).subscribe({
      next: () => { this.refresh.bump(); this.toast.ok(`Handover deleted. ${from}’s tab is back as it was.`); this.load(); },
      error: (e) => this.toast.error(e),
    }));
  }

  edit(): void {
    openColleagueDialog(this.dialog, this.data()!.colleague).subscribe((c) => c && this.load());
  }

  archive(): void {
    const c = this.data()!.colleague;
    const owes = c.totals.balance > 0 ? ` They still owe you ${rs(c.totals.balance)}; that stays on record.` : '';
    confirm(this.dialog, { title: `Remove ${c.name}?`, message: `They'll be hidden from new lunches. Their history stays and you can restore them.${owes}`, confirm: 'Remove' })
      .subscribe((ok) => ok && this.api.archiveColleague(c.id).subscribe({ next: () => { this.toast.ok(`${c.name} archived.`); this.load(); }, error: (e) => this.toast.error(e) }));
  }

  restore(): void {
    const c = this.data()!.colleague;
    this.api.restoreColleague(c.id).subscribe({ next: () => { this.toast.ok(`${c.name} is back.`); this.load(); }, error: (e) => this.toast.error(e) });
  }

  link(f: Friend): void {
    const c = this.data()!.colleague;
    this.api.linkColleague(c.id, f.user.id).subscribe({
      next: () => { this.toast.ok(`Linked. ${f.user.fullName} can now see what they owe you.`); this.load(); this.api.friends().subscribe((x) => this.friends.set(x)); },
      error: (e) => this.toast.error(e),
    });
  }

  unlink(): void {
    const c = this.data()!.colleague;
    this.api.unlinkColleague(c.id).subscribe({
      next: () => { this.toast.ok('Unlinked. Their tab is private again.'); this.load(); this.api.friends().subscribe((x) => this.friends.set(x)); },
      error: (e) => this.toast.error(e),
    });
  }

  private paidIds(): number[] {
    return (this.data()?.ledger.entries ?? []).filter((e) => e.type === 'LUNCH' && e.status === 'PAID').map((e) => e.refId);
  }
}
