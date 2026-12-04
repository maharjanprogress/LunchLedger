import { isPlatformBrowser } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, PLATFORM_ID, computed, inject, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';

/** "Resend code" that counts down until the server allows another code. */
@Component({
  selector: 'll-resend-code',
  standalone: true,
  imports: [MatButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button mat-button type="button" [disabled]="left() > 0 || busy()" (click)="resend.emit()">
      @if (left() > 0) { Resend code in {{ countdown() }} } @else { Resend code }
    </button>
  `,
  styles: `button { margin-left: -12px; }`,
})
export class ResendCodeComponent {
  /** When another code may be asked for (epoch ms). */
  readonly availableAt = input(0);
  readonly busy = input(false);
  readonly resend = output<void>();

  private now = signal(Date.now());
  protected left = computed(() => Math.max(0, Math.ceil((this.availableAt() - this.now()) / 1000)));
  protected countdown = computed(() => {
    const s = this.left();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });

  constructor() {
    if (isPlatformBrowser(inject(PLATFORM_ID))) {
      const timer = setInterval(() => this.now.set(Date.now()), 1000);
      inject(DestroyRef).onDestroy(() => clearInterval(timer));
    }
  }
}

/** Keeps only digits (pasted "482 913" works) and at most six of them. */
export function digitsOnly(value: string): string {
  return value.replace(/\D/g, '').slice(0, 6);
}
