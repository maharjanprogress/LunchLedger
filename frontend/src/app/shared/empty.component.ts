import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'll-empty',
  standalone: true,
  imports: [MatIconModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="empty">
      <mat-icon aria-hidden="true">{{ icon() }}</mat-icon>
      <b>{{ title() }}</b>
      @if (text()) { <p>{{ text() }}</p> }
      <ng-content />
    </div>
  `,
})
export class EmptyComponent {
  readonly icon = input('menu_book');
  readonly title = input.required<string>();
  readonly text = input<string | null>(null);
}
