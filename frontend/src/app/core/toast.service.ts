import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { errorMessage } from './format';

@Injectable({ providedIn: 'root' })
export class Toast {
  private snack = inject(MatSnackBar);

  ok(message: string): void {
    this.snack.open(message, 'OK', { duration: 3500 });
  }

  error(err: unknown, fallback?: string): void {
    this.snack.open(errorMessage(err, fallback), 'Dismiss', { duration: 6000 });
  }
}
