import { ApplicationConfig, isDevMode } from '@angular/core';
import { provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withInMemoryScrolling, withViewTransitions } from '@angular/router';
import { routes } from './app.routes';
import { provideClientHydration } from '@angular/platform-browser';
import { provideHttpClient, withFetch } from '@angular/common/http';
import { TranslocoHttpLoader } from './transloco-loader';
import { provideTransloco } from '@ngneat/transloco';
import { provideApi } from './core/api/api.config';
import { registerLocaleData } from '@angular/common';
import localeRo from '@angular/common/locales/ro';

function getInitialLang(): string {
  if (typeof window === 'undefined') return 'ro';
  const saved = localStorage.getItem('setora_lang');
  if (saved === 'ro' || saved === 'en') return saved;

  return navigator.language.toLowerCase().startsWith('ro') ? 'ro' : 'en';
}

registerLocaleData(localeRo);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      withViewTransitions(),
      withInMemoryScrolling({ anchorScrolling: 'enabled' }),
    ),
    provideClientHydration(),
    provideHttpClient(withFetch()),
    provideTransloco({
      config: {
        availableLangs: ['ro', 'en'],
        defaultLang: getInitialLang(),
        reRenderOnLangChange: true,
        prodMode: !isDevMode(),
      },
      loader: TranslocoHttpLoader,
    }),
    provideApi(),
  ],
};
