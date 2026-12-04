import { DOCUMENT, isPlatformBrowser } from '@angular/common';
import { Injectable, PLATFORM_ID, inject } from '@angular/core';
import { environment } from '../../../environment';

export interface LatLng {
  lat: number;
  lng: number;
}

@Injectable({ providedIn: 'root' })
export class GoogleMapsLoaderService {
  private readonly doc = inject(DOCUMENT);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly mapLanguage = 'en';

  private loadPromise: Promise<boolean> | null = null;
  private geocoder: google.maps.Geocoder | null = null;

  load(): Promise<boolean> {
    if (!isPlatformBrowser(this.platformId)) {
      return Promise.resolve(false);
    }
    if (typeof google !== 'undefined' && google.maps?.Map) {
      return Promise.resolve(true);
    }
    if (!environment.mapsApiKey) {
      return Promise.resolve(false);
    }
    if (this.loadPromise) {
      return this.loadPromise;
    }

    this.loadPromise = new Promise<boolean>((resolve) => {
      const script = this.doc.createElement('script');
      script.src =
        `https://maps.googleapis.com/maps/api/js` +
        `?key=${encodeURIComponent(environment.mapsApiKey)}` +
        `&language=${this.mapLanguage}` +
        `&v=weekly`;
      script.async = true;
      script.defer = true;
      script.onload = () => resolve(true);
      script.onerror = () => {
        this.loadPromise = null;
        resolve(false);
      };
      this.doc.head.appendChild(script);
    });

    return this.loadPromise;
  }

  async geocode(address: string, countryCode?: string): Promise<LatLng | null> {
    const ready = await this.load();
    if (!ready || !address.trim()) return null;

    this.geocoder ??= new google.maps.Geocoder();

    try {
      const { results } = await this.geocoder.geocode({
        address,
        language: this.mapLanguage,
        ...(countryCode ? { componentRestrictions: { country: countryCode } } : {}),
      });
      const loc = results[0]?.geometry?.location;
      return loc ? { lat: loc.lat(), lng: loc.lng() } : null;
    } catch {
      return null;
    }
  }
}
