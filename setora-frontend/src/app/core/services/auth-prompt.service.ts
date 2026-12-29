import { effect, inject, Injectable, signal } from '@angular/core';
import { AuthService } from './auth.service';

/**
 * Fereastra "ai nevoie de cont" pentru vizitatorii nelogați.
 * Se deschide doar prin require(), care verifică întâi sesiunea,
 * deci nu apare niciodată pentru un utilizator logat.
 */
@Injectable({ providedIn: 'root' })
export class AuthPromptService {
  private readonly auth = inject(AuthService);

  private readonly reasonKey = signal<string | null>(null);
  readonly reason = this.reasonKey.asReadonly();

  /** Unde ajunge utilizatorul după autentificare; null = pagina curentă. */
  private readonly target = signal<string | null>(null);
  readonly returnUrl = this.target.asReadonly();

  constructor() {
    effect(() => {
      if (this.auth.isAuthenticated()) this.reasonKey.set(null);
    });
  }

  /** true dacă utilizatorul e logat; altfel deschide fereastra și întoarce false. */
  require(reasonKey = 'AUTH_PROMPT.REASON.DEFAULT', returnUrl: string | null = null): boolean {
    if (this.auth.isAuthenticated()) return true;
    this.target.set(returnUrl);
    this.reasonKey.set(reasonKey);
    return false;
  }

  close(): void {
    this.reasonKey.set(null);
  }
}
