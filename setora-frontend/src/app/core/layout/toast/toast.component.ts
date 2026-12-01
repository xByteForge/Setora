import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideCheck } from '@lucide/angular';
import { ToastService } from '../../services/toast.service';

@Component({
  selector: 'app-toast',
  standalone: true,
  imports: [TranslocoModule, LucideCheck],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (toast.toast(); as t) {
      <div class="toast" role="status" aria-live="polite">
        <svg lucideCheck [size]="18" aria-hidden="true"></svg>
        <span>{{ t.key | transloco }}</span>
      </div>
    }
  `,
  styles: [`
    .toast {
      position: fixed; right: 24px; bottom: 24px; z-index: 400;
      display: flex; align-items: center; gap: 10px;
      padding: 12px 16px; border-radius: 10px;
      background: var(--ink); color: var(--paper);
      font-family: Arimo, Arial, Helvetica, sans-serif; font-size: 14px; font-weight: 700;
      box-shadow: 0 12px 32px #00000033;
      animation: toast-in 180ms cubic-bezier(0.2, 0, 0, 1);
    }
    svg { color: var(--brand-mint); }
    @keyframes toast-in {
      from { opacity: 0; transform: translateY(8px); }
      to { opacity: 1; transform: none; }
    }
    @media (prefers-reduced-motion: reduce) { .toast { animation: none; } }
  `],
})
export class ToastComponent {
  readonly toast = inject(ToastService);
}