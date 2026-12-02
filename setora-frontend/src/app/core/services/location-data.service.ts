import { Injectable, computed, signal } from '@angular/core';
import tzlookup from '@photostructure/tz-lookup';

export interface CountryOption {
  iso2: string;
  name: string;
  phonecode: string;
  latitude?: string | null;
  longitude?: string | null;
}

export interface DialCodeOption {
  iso2: string;
  code: string;
  label: string;
}

export interface IndexedCity {
  name: string;
  normalizedName: string;
  latitude?: string | null;
  longitude?: string | null;
}

export interface TimezoneOption {
  zone: string;
  label: string;
}

export interface CountryCitiesData {
  list: IndexedCity[];
  byName: Map<string, IndexedCity>;
}

export function normalizeText(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

@Injectable({ providedIn: 'root' })
export class LocationDataService {
  private readonly countriesState = signal<CountryOption[]>([]);
  private readonly cityCache = new Map<string, CountryCitiesData>();
  private countriesLoadPromise: Promise<CountryOption[]> | null = null;
  private libPromise: Promise<typeof import('country-state-city')> | null = null;

  readonly countries = this.countriesState.asReadonly();

  private readonly supportedZones = Intl.supportedValuesOf('timeZone');
  private readonly knownTimezoneSet = new Set(this.supportedZones);

  readonly timezones: TimezoneOption[] = this.supportedZones.map((zone) => ({
    zone,
    label: `${zone} · ${this.computeTzOffset(zone)}`,
  }));

  readonly dialCodes = computed<DialCodeOption[]>(() => {
    const options = this.countriesState()
      .map((c) => {
        const code = this.normalizeDialCode(c.phonecode);
        if (!code) return null;
        return {
          iso2: c.iso2,
          code,
          label: `${c.iso2} ${code}`,
        };
      })
      .filter((opt): opt is DialCodeOption => opt !== null)
      .sort((a, b) => a.iso2.localeCompare(b.iso2));

    return options.length ? options : [{ iso2: 'RO', code: '+40', label: 'RO +40' }];
  });

  private getLib(): Promise<typeof import('country-state-city')> {
    if (!this.libPromise) {
      this.libPromise = import('country-state-city');
    }
    return this.libPromise;
  }

  async loadCountries(): Promise<CountryOption[]> {
    if (this.countriesState().length > 0) return this.countriesState();
    if (!this.countriesLoadPromise) {
      this.countriesLoadPromise = this.getLib().then(({ Country }) => {
        const list = Country.getAllCountries()
          .map((c) => ({
            iso2: c.isoCode,
            name: c.name,
            phonecode: c.phonecode,
            latitude: c.latitude,
            longitude: c.longitude,
          }))
          .sort((a, b) => a.name.localeCompare(b.name));
        this.countriesState.set(list);
        return list;
      });
    }
    return this.countriesLoadPromise;
  }

  async getCities(iso2: string): Promise<CountryCitiesData> {
    const code = iso2.toUpperCase();
    const cached = this.cityCache.get(code);
    if (cached) return cached;

    try {
      const { City, State, Country } = await this.getLib();
      let entries: { name: string; latitude?: string | null; longitude?: string | null }[] =
        City.getCitiesOfCountry(code) ?? [];

      if (entries.length === 0) {
        entries = State.getStatesOfCountry(code) ?? [];
      }

      if (entries.length === 0) {
        const country = Country.getCountryByCode(code);
        if (country) {
          entries = [
            {
              name: country.name,
              latitude: country.latitude,
              longitude: country.longitude,
            },
          ];
        }
      }

      const byName = new Map<string, IndexedCity>();
      for (const entry of entries) {
        if (!byName.has(entry.name)) {
          byName.set(entry.name, {
            name: entry.name,
            normalizedName: normalizeText(entry.name),
            latitude: entry.latitude,
            longitude: entry.longitude,
          });
        }
      }

      const list = Array.from(byName.values()).sort((a, b) =>
        a.normalizedName < b.normalizedName ? -1 : a.normalizedName > b.normalizedName ? 1 : 0,
      );

      const data: CountryCitiesData = { list, byName };
      this.cityCache.set(code, data);
      return data;
    } catch {
      const empty: CountryCitiesData = { list: [], byName: new Map() };
      this.cityCache.set(code, empty);
      return empty;
    }
  }

  getDialCode(iso2: string): string | null {
    const normalizedIso2 = iso2.toUpperCase();
    return this.dialCodes().find((opt) => opt.iso2 === normalizedIso2)?.code ?? null;
  }

  detectTimezone(latitude: number, longitude: number): string | null {
    try {
      const raw = tzlookup(latitude, longitude);
      if (!raw) return null;
      if (this.knownTimezoneSet.has(raw)) return raw;

      const canonical = new Intl.DateTimeFormat('en-US', { timeZone: raw }).resolvedOptions()
        .timeZone;

      return this.knownTimezoneSet.has(canonical) ? canonical : null;
    } catch {
      return null;
    }
  }

  private computeTzOffset(zone: string): string {
    try {
      const parts = new Intl.DateTimeFormat('en', {
        timeZone: zone,
        timeZoneName: 'longOffset',
      }).formatToParts(new Date());
      const raw = parts.find((p) => p.type === 'timeZoneName')?.value ?? 'GMT';
      return raw === 'GMT' ? 'UTC+00:00' : raw.replace('GMT', 'UTC');
    } catch {
      return 'UTC';
    }
  }

  private normalizeDialCode(raw: string | undefined): string | null {
    const first = raw?.split(',')[0].split('-')[0].trim();
    if (!first) return null;
    return first.startsWith('+') ? first : `+${first}`;
  }
}
