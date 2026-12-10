import { Injectable, effect, inject, signal } from '@angular/core';
import { TranslocoService } from '@ngneat/transloco';

export type AppLanguage = 'ro' | 'en';

const STORAGE_KEY = 'setora_lang';
const SUPPORTED_LANGS: readonly AppLanguage[] = ['ro', 'en'];
const DEFAULT_LANG: AppLanguage = 'en';

@Injectable({ providedIn: 'root' })
export class LanguageService {
  private readonly transloco = inject(TranslocoService);

  readonly currentLang = signal<AppLanguage>(this.getInitialLang());

  constructor() {
    effect(() => {
      const lang = this.currentLang();
      this.transloco.setActiveLang(lang);

      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(STORAGE_KEY, lang);
      }
      if (typeof document !== 'undefined') {
        document.documentElement.lang = lang;
      }
    });
  }

  setLang(lang: string): void {
    if (this.isSupported(lang)) {
      this.currentLang.set(lang);
    }
  }

  private isSupported(lang: string | null): lang is AppLanguage {
    return lang !== null && (SUPPORTED_LANGS as readonly string[]).includes(lang);
  }

  private getInitialLang(): AppLanguage {
    if (typeof localStorage === 'undefined') {
      return DEFAULT_LANG;
    }
    const saved = localStorage.getItem(STORAGE_KEY);
    return this.isSupported(saved) ? saved : DEFAULT_LANG;
  }
}
