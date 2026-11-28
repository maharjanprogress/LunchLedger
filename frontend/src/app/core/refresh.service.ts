import { Injectable, signal } from '@angular/core';

/** Bumped after any write so badges in the shell (friend requests, etc.) can reload. */
@Injectable({ providedIn: 'root' })
export class RefreshService {
  readonly tick = signal(0);
  bump(): void { this.tick.update((n) => n + 1); }
}
