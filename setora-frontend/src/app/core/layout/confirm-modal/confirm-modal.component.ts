import { ChangeDetectionStrategy, Component, HostListener, input, output } from '@angular/core';
import { TranslocoDirective } from '@ngneat/transloco';

export type ConfirmVariant = 'danger' | 'primary';

@Component({
  selector: 'app-confirm-modal',
  standalone: true,
  imports: [TranslocoDirective],
  templateUrl: './confirm-modal.component.html',
  styleUrl: './confirm-modal.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmModalComponent {
  readonly open = input(false);
  readonly title = input('');
  readonly titleKey = input<string | null>(null);
  readonly message = input('');
  readonly messageKey = input<string | null>(null);
  readonly confirmKey = input<string | null>(null);
  readonly cancelKey = input<string | null>(null);
  readonly variant = input<ConfirmVariant>('danger');

  readonly confirm = output<void>();
  readonly dismiss = output<void>();

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.open()) {
      this.dismiss.emit();
    }
  }
}
