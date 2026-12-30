import { ChangeDetectionStrategy, Component, HostListener, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TranslocoDirective } from '@ngneat/transloco';
import { LucideLock, LucideX } from '@lucide/angular';
import { AuthPromptService } from '../../services/auth-prompt.service';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-auth-prompt-modal',
  standalone: true,
  imports: [RouterLink, TranslocoDirective, LucideLock, LucideX],
  templateUrl: './auth-prompt-modal.component.html',
  styleUrl: './auth-prompt-modal.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AuthPromptModalComponent {
  readonly prompt = inject(AuthPromptService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly open = computed(() => this.prompt.reason() !== null && !this.auth.isAuthenticated());

  /** Revenim pe pagina curentă după autentificare. */
  returnParams(): { returnUrl: string } {
    return { returnUrl: this.prompt.returnUrl() ?? this.router.url };
  }

  close(): void {
    this.prompt.close();
  }

  @HostListener('document:keydown.escape')
  onEsc(): void {
    if (this.open()) this.close();
  }
}
