import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideZoneChangeDetection } from '@angular/core';
import { provideRouter, TitleStrategy } from '@angular/router';
import { routes } from './app.routes';
import { MarketlaneTitleStrategy } from './marketlane-title.strategy';
import { authInterceptor } from './services/auth.interceptor';

/**
 * Root Angular application configuration providing routing and JWT-authenticated HTTP client.
 */
export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideRouter(routes),
    { provide: TitleStrategy, useClass: MarketlaneTitleStrategy },
    provideHttpClient(withInterceptors([authInterceptor]))
  ]
};
