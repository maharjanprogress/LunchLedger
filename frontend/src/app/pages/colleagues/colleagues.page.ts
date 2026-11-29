import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural, relDay } from '../../core/format';
import { Colleague } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { openColleagueDialog } from '../../shared/colleague.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { RsPipe } from '../../shared/pipes';
import { StatusComponent } from '../../shared/status.component';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, MatSlideToggleModule, MatTooltipModule, AvatarComponent, EmptyComponent, StatusComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-head">
        <div><h1>Colleagues</h1><p class="sub">Everyone you buy lunch for. Each has a page in your khata.</p></div>
        <button mat-flat-button (click)="add()"><mat-icon>person_add</mat-icon>Add colleague</button>
      </header>

      <div class="toolbar">
        <label class="search"><mat-icon aria-hidden="true">search</mat-icon><input type="search" placeholder="Search by name" [ngModel]="q()" (ngModelChange)="q.set($event)" aria-label="Search colleagues"></label>
        @if (archivedCount() > 0) {
          <mat-slide-toggle [checked]="showArchived()" (change)="showArchived.set($event.checked)">Show archived ({{ archivedCount() }})</mat-slide-toggle>
        }
      </div>

      @if (list()) {
        <section class="sheet ruled">
          @for (c of visible(); track c.id) {
            <a class="ruled-row" [routerLink]="['/colleagues', c.id]" [class.archived]="c.archived">
              <ll-avatar [name]="c.name" [id]="c.id" [self]="c.self" [size]="32" />
              <span class="who">
                <b>{{ c.self ? 'Me' : c.name }}
                  @if (c.regular && !c.self) { <mat-icon class="mini" matTooltip="Regular" aria-label="Regular">star</mat-icon> }
                  @if (c.linkedUser) { <mat-icon class="mini" [matTooltip]="'Linked to @' + c.linkedUser.username" aria-label="Linked to a friend">link</mat-icon> }
                </b>
                <span>{{ context(c) }}</span>
              </span>
              <span class="fig">
                @if (c.self) { <span class="amt">{{ c.totals.totalOwed | rs }}</span><span class="cap">you ate</span> }
                @else if (c.totals.balance > 0) { <span class="amt">{{ c.totals.balance | rs }}</span> }
                @else if (c.totals.balance < 0) { <span class="amt credit">{{ -c.totals.balance | rs }}</span><span class="cap">credit</span> }
              </span>
              <span class="st">
                @if (c.archived) { <span class="small muted">Archived</span> }
                @else if (c.totals.balance > 0) { <ll-status status="OWES" /> }
                @else if (c.totals.balance < 0) { <ll-status status="CREDIT" /> }
                @else if (c.totals.totalOwed > 0) { <ll-status status="CLEAR" /> }
              </span>
            </a>
          } @empty {
            @if (q()) { <ll-empty icon="search_off" [title]="'No one called “' + q() + '”'" /> }
          }
        </section>
        @if (onlyMe()) {
          <section class="sheet hint-sheet">
            <ll-empty icon="group_add" title="Add the people you eat with" text="Just a name is enough. If they're on LunchLedger, link them from Friends so they can see their tab.">
              <button mat-stroked-button (click)="add()">Add colleague</button>
            </ll-empty>
          </section>
        }
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .search { display: flex; align-items: center; gap: 8px; height: 44px; padding: 0 12px; border: 1px solid var(--rule); border-radius: 10px; background: var(--paper); flex: 0 1 340px; }
    .search:focus-within { outline: 2px solid var(--ballpoint); outline-offset: -1px; border-color: transparent; }
    .search mat-icon { color: var(--ink-3); }
    .search input { border: 0; outline: 0; background: transparent; font: inherit; color: var(--ink); flex: 1; min-width: 0; }
    .ruled-row { grid-template-columns: 32px minmax(0, 1fr) auto 110px; }
    .ruled-row.archived { opacity: .7; }
    .who b { display: flex !important; align-items: center; gap: 4px; }
    .mini { width: 16px; height: 16px; font-size: 16px; color: var(--ink-3); }
    .st { text-align: right; }
    .fig { display: grid; justify-items: end; }
    .cap { font-size: 12px; color: var(--ink-2); line-height: 1.2; }
    .amt.credit { color: var(--partial); }
    .hint-sheet { margin-top: 16px; }
    @media (max-width: 560px) { .ruled-row { grid-template-columns: 32px minmax(0, 1fr) auto; } .st { display: none; } }
  `,
})
export class ColleaguesPage {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private router = inject(Router);

  protected list = signal<Colleague[] | null>(null);
  protected q = signal('');
  protected showArchived = signal(false);
  protected archivedCount = computed(() => (this.list() ?? []).filter((c) => c.archived).length);
  protected onlyMe = computed(() => (this.list() ?? []).filter((c) => !c.self).length === 0);
  protected visible = computed(() => {
    const q = this.q().trim().toLowerCase();
    return (this.list() ?? []).filter((c) => (this.showArchived() || !c.archived) && (!q || c.name.toLowerCase().includes(q) || (c.self && 'me'.includes(q))));
  });

  constructor() { this.load(); }

  load(): void {
    this.api.colleagues(true).subscribe({ next: (c) => this.list.set(c), error: (e) => { this.list.set([]); this.toast.error(e); } });
  }

  add(): void {
    openColleagueDialog(this.dialog).subscribe((c) => {
      if (!c) return;
      this.toast.ok(`${c.name} added to your khata.`);
      this.load();
    });
  }

  protected context(c: Colleague): string {
    if (c.self) return c.totals.lastLunchDate ? `Last lunch ${relDay(c.totals.lastLunchDate)}` : 'Your own food goes here';
    if (c.totals.unpaidCount > 0) return `${plural(c.totals.unpaidCount, 'unpaid lunch', 'unpaid lunches')} · last lunch ${relDay(c.totals.lastLunchDate)}`;
    if (c.totals.lastLunchDate) return `Last lunch ${relDay(c.totals.lastLunchDate)}`;
    return c.notes || 'No lunches yet';
  }
}
