import { ChangeDetectionStrategy, Component, OnDestroy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Subject, Subscription, debounceTime, distinctUntilChanged, switchMap, of } from 'rxjs';
import { Api } from '../../core/api.service';
import { Colleague, Friend, FriendRequests, UserSearchResult } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatIconModule, MatMenuModule, MatProgressSpinnerModule, AvatarComponent, EmptyComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './friends.page.html',
  styleUrl: './friends.page.scss',
})
export class FriendsPage implements OnDestroy {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private refresh = inject(RefreshService);

  protected q = '';
  private q$ = new Subject<string>();
  private sub: Subscription;
  protected results = signal<UserSearchResult[] | null>(null);
  protected searching = signal(false);
  protected requests = signal<FriendRequests>({ incoming: [], outgoing: [] });
  protected friends = signal<Friend[] | null>(null);
  protected colleagues = signal<Colleague[]>([]);

  constructor() {
    this.sub = this.q$.pipe(
      debounceTime(250), distinctUntilChanged(),
      switchMap((q) => { this.searching.set(q.trim().length >= 2); return q.trim().length >= 2 ? this.api.searchUsers(q.trim()) : of(null); }),
    ).subscribe({ next: (r) => { this.results.set(r); this.searching.set(false); }, error: (e) => { this.searching.set(false); this.toast.error(e); } });
    this.loadAll();
  }

  ngOnDestroy(): void { this.sub.unsubscribe(); }

  onQuery(v: string): void { this.q = v; this.q$.next(v); }

  loadAll(): void {
    this.api.friendRequests().subscribe((r) => this.requests.set(r));
    this.api.friends().subscribe((f) => this.friends.set(f));
    this.api.colleagues().subscribe((c) => this.colleagues.set(c.filter((x) => !x.self)));
  }

  private after(msg: string): void {
    this.toast.ok(msg);
    this.refresh.bump();
    this.loadAll();
    if (this.q.trim().length >= 2) this.api.searchUsers(this.q.trim()).subscribe((r) => this.results.set(r));
  }

  send(r: UserSearchResult): void {
    this.api.sendFriendRequest(r.user.id).subscribe({
      next: () => this.after(r.relation === 'REQUEST_RECEIVED' ? `You and ${r.user.fullName} are now friends.` : `Request sent to ${r.user.fullName}.`),
      error: (e) => this.toast.error(e),
    });
  }

  accept(id: number, name: string): void {
    this.api.acceptFriendRequest(id).subscribe({ next: () => this.after(`You and ${name} are now friends. Link them to a colleague so they can see their tab.`), error: (e) => this.toast.error(e) });
  }

  dropRequest(id: number, msg: string): void {
    this.api.removeFriendRequest(id).subscribe({ next: () => this.after(msg), error: (e) => this.toast.error(e) });
  }

  unlinkedColleagues(): Colleague[] {
    return this.colleagues().filter((c) => !c.linkedUser);
  }

  link(f: Friend, c: Colleague): void {
    this.api.linkColleague(c.id, f.user.id).subscribe({ next: () => this.after(`${c.name} is now linked to @${f.user.username}. They can see what they owe you.`), error: (e) => this.toast.error(e) });
  }

  unlink(f: Friend): void {
    if (!f.myColleague) return;
    this.api.unlinkColleague(f.myColleague.id).subscribe({ next: () => this.after('Unlinked. Their tab is private again.'), error: (e) => this.toast.error(e) });
  }

  unfriend(f: Friend): void {
    confirm(this.dialog, {
      title: `Unfriend ${f.user.fullName}?`,
      message: 'Any colleague links between you are removed, so neither of you sees the other\'s tab. Lunch and payment history stays.',
      confirm: 'Unfriend', danger: true,
    }).subscribe((ok) => ok && this.api.unfriend(f.user.id).subscribe({ next: () => this.after(`You and ${f.user.fullName} are no longer friends.`), error: (e) => this.toast.error(e) }));
  }
}
