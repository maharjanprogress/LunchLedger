import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { identityColor, initials } from '../core/identity';

@Component({
  selector: 'll-avatar',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (src()) {
      <img [src]="src()" [alt]="''" [style.width.px]="size()" [style.height.px]="size()" referrerpolicy="no-referrer">
    } @else {
      <span class="ini" [style.background]="color()" [style.width.px]="size()" [style.height.px]="size()"
            [style.font-size.px]="size() * 0.4" aria-hidden="true">{{ text() }}</span>
    }
  `,
  styles: `
    :host { display: inline-flex; flex: none; }
    img, .ini { border-radius: 50%; display: grid; place-items: center; object-fit: cover; }
    .ini { color: #fff; font-weight: 600; line-height: 1; letter-spacing: .02em; }
  `,
})
export class AvatarComponent {
  readonly name = input.required<string>();
  readonly id = input<number>(0);
  readonly self = input(false);
  readonly src = input<string | undefined>(undefined);
  readonly size = input(32);
  protected readonly color = computed(() => identityColor(this.id(), this.self()));
  protected readonly text = computed(() => (this.self() ? 'Me' : initials(this.name())));
}
