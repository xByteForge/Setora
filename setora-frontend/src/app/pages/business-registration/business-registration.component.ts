import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  HostListener,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ApiError } from '../../core/api/api-error.interceptor';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule, TranslocoService } from '@ngneat/transloco';
import { BusinessLocationMapComponent } from './business-location-map/business-location-map.component';
import { CityComboboxComponent } from './city-combobox/city-combobox.component';
import {
  EMPTY,
  Observable,
  catchError,
  combineLatest,
  debounceTime,
  distinctUntilChanged,
  map,
  of,
  switchMap,
  timer,
} from 'rxjs';
import { BusinessService } from '../../core/services/business.service';
import { BusinessDiscoveryService } from '../../core/services/business-discovery.service';
import {
  CountryCitiesData,
  LocationDataService,
  normalizeText,
} from '../../core/services/location-data.service';
import {
  BusinessLocationRequest,
  CreateBusinessRequest,
  UpdateBusinessRequest,
} from '../../core/models/business-registration';
import { Business } from '../../core/models/business.model';
import { BusinessDetail } from '../../core/ui-models/business-detail.model';
import { BusinessCategory } from '../../core/models/business-category.model';
import { toRelativeAssetUrl } from '../../core/utils/asset-url.util';
import {
  ACCEPTED_TYPES,
  BUSINESS_CATEGORIES,
  FieldName,
  MAX_PHOTOS,
  MAX_PHOTO_BYTES,
  PREFILL_DEMO,
  PhotoItem,
  SECTION_IDS,
  SectionId,
  TAG_IDS,
  demoPhoto,
  slugValidator,
  slugify,
} from './business-registration.util';
import {
  BusinessOperationMode,
  BusinessRegistrationStatusComponent,
  RegisteredBusinessSummary,
} from './business-registration-status/business-registration-status.component';
import { LatLng } from '../../core/services/maps-loader.service';

@Component({
  selector: 'app-business-registration',
  standalone: true,
  imports: [
    TranslocoModule,
    ReactiveFormsModule,
    BusinessRegistrationStatusComponent,
    BusinessLocationMapComponent,
    CityComboboxComponent,
  ],
  templateUrl: './business-registration.component.html',
  styleUrl: './business-registration.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '[class.is-embedded]': 'embedded()',
  },
})
export class BusinessRegistrationComponent implements AfterViewInit {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly doc = inject(DOCUMENT);
  private readonly destroyRef = inject(DestroyRef);
  private readonly transloco = inject(TranslocoService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly businessService = inject(BusinessService);
  private readonly discoveryService = inject(BusinessDiscoveryService);
  private readonly locationData = inject(LocationDataService);

  readonly mode = input<BusinessOperationMode>('register');
  readonly initialBusiness = input<Business | null>(null);
  readonly embedded = input<boolean>(false);
  readonly categoryLocked = input<boolean>(false);

  readonly saved = output<BusinessDetail>();
  readonly statusChange = output<'form' | 'pending' | 'success'>();

  // data exposed to the template
  readonly sectionIds = SECTION_IDS;
  readonly categories = computed(() => {
    const loaded = this.discoveryService.categoryItems();
    return loaded.length ? loaded : BUSINESS_CATEGORIES;
  });
  readonly countries = this.locationData.countries;
  readonly dialCodes = this.locationData.dialCodes;
  readonly timezones = this.locationData.timezones;
  readonly citiesData = signal<CountryCitiesData>({ list: [], byName: new Map() });
  readonly cities = computed(() => this.citiesData().list);
  readonly citiesLoading = signal(false);
  readonly coordinates = signal(
    { lat: 44.447, lng: 26.098 },
    { equal: (a, b) => a.lat === b.lat && a.lng === b.lng },
  );
  readonly savedCoordinates = signal<LatLng | null>(null);

  private readonly originalSlug = signal<string | null>(null);

  /* ---------------- form ---------------- */

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    slug: ['', [Validators.required, slugValidator]],
    description: ['', [Validators.maxLength(500)]],
    email: ['', [Validators.required, Validators.email]],
    phoneCode: ['RO'],
    phone: ['', [Validators.pattern(/^[0-9][0-9 .-]{5,14}$/)]],
    country: ['RO', [Validators.required]],
    city: ['', [Validators.required]],
    address: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(120)]],
    postalCode: ['', [Validators.pattern(/^[A-Za-z0-9][A-Za-z0-9 -]{2,9}$/)]],
    timezone: ['Europe/Bucharest', [Validators.required]],
  });

  private readonly formRevision = signal(0);
  private readonly formChanges = toSignal(this.form.valueChanges, { initialValue: null });

  readonly values = computed(() => {
    this.formChanges();
    this.formRevision();
    return this.form.getRawValue();
  });

  readonly selectedCountry = computed(() => this.values().country);

  readonly selectedCity = computed(() => this.values().city);

  readonly submitted = signal(false);
  readonly registered = signal(false);
  readonly submitError = signal<string | null>(null);

  readonly registrationStatus = signal<'form' | 'pending' | 'success'>('form');
  readonly summary = signal<RegisteredBusinessSummary | null>(null);

  /* ---------------- other state ---------------- */

  readonly selectedCategory = signal<BusinessCategory | null>(null);
  readonly tags = signal<string[]>([]);
  readonly photos = signal<PhotoItem[]>([]);
  readonly galleryIds = signal<string[]>([]);
  readonly coverId = signal<string | null>(null);
  readonly photoError = signal<'type' | 'size' | 'max' | null>(null);
  readonly dragOver = signal(false);
  readonly slugTaken = signal(false);

  readonly tagQuery = signal('');
  readonly tagOpen = signal(false);
  readonly tagActive = signal(0);

  readonly timezoneManual = signal(false);
  readonly activeSection = signal<SectionId>('section-profile');

  private slugManual = false;
  private phoneCodeManual = false;

  /* ---------------- i18n-driven signals ---------------- */

  private readonly tagLabels = toSignal(
    this.transloco.selectTranslateObject('BUSINESS_REGISTRATION.TAG_OPTIONS') as Observable<
      Record<string, string>
    >,
    { initialValue: {} as Record<string, string> },
  );

  /* ---------------- derived state ---------------- */

  readonly isEditMode = computed(() => this.mode() === 'edit');

  readonly currentCountry = computed(
    () => this.countries().find((c) => c.iso2 === this.selectedCountry()) ?? null,
  );

  readonly currentCity = computed(() => this.citiesData().byName.get(this.selectedCity()) ?? null);

  readonly cityCenter = computed<LatLng>(() => {
    const { country, city } = this.values();
    const citiesData = this.citiesData();

    const matchedCity = city ? citiesData.byName.get(city) : undefined;
    if (matchedCity?.latitude && matchedCity?.longitude) {
      return {
        lat: Number(matchedCity.latitude),
        lng: Number(matchedCity.longitude),
      };
    }

    const matchedCountry = this.locationData
      .countries()
      .find((c) => c.iso2 === country.toUpperCase());

    if (matchedCountry?.latitude && matchedCountry?.longitude) {
      return {
        lat: Number(matchedCountry.latitude),
        lng: Number(matchedCountry.longitude),
      };
    }

    const firstCity = citiesData.list[0];
    if (firstCity?.latitude && firstCity?.longitude) {
      return {
        lat: Number(firstCity.latitude),
        lng: Number(firstCity.longitude),
      };
    }

    return { lat: 44.447, lng: 26.098 };
  });

  readonly categoryMissing = computed(() => !this.selectedCategory() && this.submitted());

  readonly suggestion = computed(() => {
    const slug = this.values().slug;
    if (!this.slugTaken() || !slug) return null;
    const cityName = this.currentCity()?.name;
    return cityName ? `${slug}-${slugify(cityName)}` : `${slug}-2`;
  });

  /** True when the handle blocks registration (taken, malformed, empty). */
  readonly slugInvalid = computed(() => {
    this.values();
    this.slugTaken();
    return this.form.controls.slug.invalid;
  });

  readonly availableTags = computed(() => {
    const selected = new Set(this.tags());
    const q = normalizeText(this.tagQuery());
    return TAG_IDS.filter((id) => !selected.has(id))
      .map((id) => ({ id, label: this.tagLabels()[id] ?? id }))
      .filter((t) => !q || normalizeText(t.label).includes(q));
  });

  /** Offers to add the typed text as a custom tag when no exact match exists. */
  readonly customTagCandidate = computed(() => {
    const raw = this.tagQuery().trim();
    if (raw.length < 2) return null;
    const q = normalizeText(raw);
    const exists =
      this.tags().some((t) => normalizeText(this.tagLabel(t)) === q) ||
      TAG_IDS.some((id) => normalizeText(this.tagLabels()[id] ?? id) === q);
    return exists ? null : raw;
  });

  readonly tagOptionCount = computed(
    () => this.availableTags().length + (this.customTagCandidate() ? 1 : 0),
  );

  readonly coverPhoto = computed(() => {
    const photos = this.photos();
    return photos.find((p) => p.id === this.coverId()) ?? photos[0] ?? null;
  });

  readonly thumbnails = computed(() => {
    const cover = this.coverPhoto();
    const byId = new Map(this.photos().map((p) => [p.id, p]));
    return this.galleryIds()
      .map((id) => byId.get(id))
      .filter((p): p is PhotoItem => !!p && p.id !== cover?.id)
      .slice(0, 2);
  });

  readonly geocodeQuery = computed(() => {
    const v = this.values();
    if (!v.address.trim()) return '';
    return [v.address.trim(), v.postalCode.trim(), v.city].filter(Boolean).join(', ');
  });

  readonly location = computed<BusinessLocationRequest>(() => {
    const { lat, lng } = this.coordinates();
    const v = this.values();
    const address = v.address.trim();
    const postalCode = v.postalCode.trim();
    const country = v.country.trim().toUpperCase();
    return {
      locationName: this.currentCity()?.name ?? this.selectedCity(),
      address: address || null,
      postalCode: postalCode || null,
      country: country || null,
      latitude: lat,
      longitude: lng,
    };
  });

  readonly phoneDisplay = computed(() => {
    const { phone, phoneCode } = this.values();
    if (!phone.trim()) return '';
    const dial = this.resolveDialCode(phoneCode);
    return `${dial} ${phone.trim()}`;
  });

  readonly phonePayload = computed(() => {
    const { phone, phoneCode } = this.values();
    const digits = phone.replace(/[\s.-]+/g, '').replace(/^0+/, '');
    if (!digits) return null;
    const dial = this.resolveDialCode(phoneCode);
    return `${dial.trim()}${digits}`;
  });

  private resolveDialCode(phoneCode: string): string {
    const matched = this.dialCodes().find((opt) => opt.iso2 === phoneCode)?.code;
    if (matched) return matched;
    if (phoneCode.startsWith('+')) return phoneCode;
    return '+40';
  }

  previewAddress(cityName: string, countryName: string): string {
    const v = this.values();
    const cityLine = [v.city ? cityName : '', v.postalCode.trim()].filter(Boolean).join(' ');
    return [v.address.trim(), cityLine, v.country ? countryName : ''].filter(Boolean).join(', ');
  }

  /* ---------------- lifecycle ---------------- */

  constructor() {
    if (PREFILL_DEMO) this.applyDemo();
    void this.syncCountryLocation(this.form.controls.country.value, false);

    // auto-generate the handle from the business name until the user edits it
    this.form.controls.name.valueChanges.pipe(takeUntilDestroyed()).subscribe((name) => {
      if (!this.slugManual) this.form.controls.slug.setValue(slugify(name));
    });

    // live slug availability check
    this.form.controls.slug.valueChanges
      .pipe(
        map((raw) => raw.trim().toLowerCase()),
        debounceTime(350),
        distinctUntilChanged(),
        switchMap((slug) => {
          this.setSlugTakenState(false);
          if (
            !slug ||
            slug === this.originalSlug() ||
            this.form.controls.slug.hasError('slugFormat')
          ) {
            return EMPTY;
          }
          return this.businessService.checkSlugAvailability(slug).pipe(catchError(() => of(null)));
        }),
        takeUntilDestroyed(),
      )
      .subscribe((res) => {
        if (!res) return;
        this.setSlugTakenState(!res.available);
      });

    this.form.controls.country.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((iso2) => void this.syncCountryLocation(iso2, true));

    effect(() => {
      const { lat, lng } = this.coordinates();
      if (this.timezoneManual()) return;
      const detected = this.locationData.detectTimezone(lat, lng);
      if (detected && this.form.controls.timezone.value !== detected) {
        this.form.controls.timezone.setValue(detected, { emitEvent: false });
      }
    });

    effect(() => {
      const biz = this.initialBusiness();
      if (biz) {
        untracked(() => this.applyBusiness(biz));
      }
    });

    effect(() => {
      const status = this.registrationStatus();
      untracked(() => this.statusChange.emit(status));
    });

    this.destroyRef.onDestroy(() => {
      this.photos().forEach((p) => p.objectUrl && URL.revokeObjectURL(p.src));
    });
  }

  ngAfterViewInit(): void {
    this.observeSections();
  }

  private applyBusiness(biz: Business): void {
    this.slugManual = true;
    this.originalSlug.set(biz.slug);
    this.setSlugTakenState(false);

    const { phoneCode, localPhone } = this.splitPhone(biz.phone);
    this.phoneCodeManual = Boolean(biz.phone);
    this.timezoneManual.set(Boolean(biz.timezone));

    const countryCode = biz.location.country?.trim().toUpperCase() || 'RO';
    const cityName = biz.location.locationName ?? '';
    this.form.patchValue(
      {
        name: biz.name,
        slug: biz.slug,
        description: biz.description ?? '',
        email: biz.email,
        phoneCode,
        phone: localPhone,
        country: countryCode,
        city: cityName,
        address: biz.location.address ?? '',
        postalCode: biz.location.postalCode ?? '',
        timezone: biz.timezone || 'Europe/Bucharest',
      },
      { emitEvent: false },
    );
    this.form.controls.slug.updateValueAndValidity({ emitEvent: false });
    this.formRevision.update((v) => v + 1);
    if (countryCode !== 'RO') {
      void this.syncCountryLocation(countryCode, false);
    }

    if (biz.location.latitude !== null && biz.location.longitude !== null) {
      const coords = { lat: biz.location.latitude, lng: biz.location.longitude };
      this.coordinates.set(coords);
      this.savedCoordinates.set(coords);
    } else {
      this.savedCoordinates.set(null);
    }

    const cats = this.categories();
    const cat =
      cats.find((c) => c.id === biz.category.id) ??
      cats.find((c) => c.name.toLowerCase() === biz.category.name.toLowerCase()) ??
      biz.category;
    this.selectedCategory.set(cat);
    this.tags.set([...(biz.tags ?? [])]);

    this.photos().forEach((p) => p.objectUrl && URL.revokeObjectURL(p.src));
    const urls = Array.from(
      new Set([...(biz.thumbnailUrl ? [biz.thumbnailUrl] : []), ...(biz.photoUrls ?? [])]),
    );
    const items: PhotoItem[] = urls.map((src, idx) => ({
      id: `existing-${biz.id}-${idx}`,
      name: `photo-${idx + 1}`,
      src,
      objectUrl: false,
    }));
    this.photos.set(items);
    this.coverId.set(items[0]?.id ?? null);
    this.galleryIds.set(items.slice(1, 3).map((p) => p.id));
  }

  private splitPhone(phone: string | null): { phoneCode: string; localPhone: string } {
    if (!phone) return { phoneCode: 'RO', localPhone: '' };
    const trimmed = phone.trim();
    const matchedDial = [...this.dialCodes()]
      .sort((a, b) => b.code.length - a.code.length)
      .find((d) => trimmed.startsWith(d.code));
    if (matchedDial) {
      return {
        phoneCode: matchedDial.iso2,
        localPhone: trimmed.slice(matchedDial.code.length).trim(),
      };
    }
    if (trimmed.startsWith('+40')) {
      return { phoneCode: 'RO', localPhone: trimmed.slice(3).trim() };
    }
    return { phoneCode: 'RO', localPhone: trimmed.replace(/^\+/, '') };
  }

  returnToForm(): void {
    this.registrationStatus.set('form');
    this.submitted.set(false);
    window.scrollTo({ top: 0 });
  }

  private countrySyncId = 0;

  private async syncCountryLocation(iso2: string, updateDialCode: boolean): Promise<void> {
    const syncId = ++this.countrySyncId;
    this.citiesLoading.set(true);

    try {
      const [, data] = await Promise.all([
        this.locationData.loadCountries(),
        this.locationData.getCities(iso2),
      ]);

      if (syncId !== this.countrySyncId) {
        return;
      }

      if (updateDialCode && !this.phoneCodeManual) {
        this.form.controls.phoneCode.setValue(iso2);
      } else if (
        this.isEditMode() &&
        !this.form.controls.phone.dirty &&
        !this.form.controls.phoneCode.dirty
      ) {
        const bizPhone = this.initialBusiness()?.phone ?? null;
        if (bizPhone) {
          const { phoneCode, localPhone } = this.splitPhone(bizPhone);
          this.form.patchValue({ phoneCode, phone: localPhone }, { emitEvent: false });
          this.formRevision.update((v) => v + 1);
        }
      }

      this.citiesData.set(data);

      const currentCity = this.form.controls.city.value;
      if (currentCity && !data.byName.has(currentCity)) {
        const norm = normalizeText(currentCity);
        const matched = data.list.find((c) => c.normalizedName === norm);
        if (matched) {
          this.form.controls.city.setValue(matched.name, { emitEvent: false });
          this.formRevision.update((v) => v + 1);
        } else if (updateDialCode) {
          this.form.controls.city.setValue('');
          this.form.controls.city.markAsUntouched();
        }
      }
    } catch {
      if (syncId !== this.countrySyncId) {
        return;
      }

      if (updateDialCode && !this.phoneCodeManual) {
        this.form.controls.phoneCode.setValue(iso2);
      }

      this.citiesData.set({ list: [], byName: new Map() });
      if (updateDialCode) {
        this.form.controls.city.setValue('');
        this.form.controls.city.markAsUntouched();
      }
    } finally {
      if (syncId === this.countrySyncId) {
        this.citiesLoading.set(false);
      }
    }
  }

  private setSlugTakenState(taken: boolean): void {
    this.slugTaken.set(taken);
    const control = this.form.controls.slug;
    const errors = { ...(control.errors ?? {}) };
    if (taken) {
      errors['taken'] = true;
      control.setErrors(errors, { emitEvent: false });
    } else if (errors['taken']) {
      delete errors['taken'];
      control.setErrors(Object.keys(errors).length ? errors : null, { emitEvent: false });
    }
  }

  private applyDemo(): void {
    this.slugManual = true;
    this.form.patchValue(
      {
        name: 'Studio Verde',
        slug: 'studio-verde',
        description:
          'Un salon luminos, unde timpul pentru tine începe cu un tuns, un coafat și un moment de liniște.',
        email: 'contact@studioverde.example',
        phone: '700 000 456',
        country: 'RO',
        city: 'Bucharest',
        address: 'Bd. Dacia 34',
        postalCode: '010403',
        timezone: 'Europe/Bucharest',
      },
      { emitEvent: false },
    );
    this.selectedCategory.set(this.categories()[0]);
    this.tags.set(['HAIRSTYLE', 'STYLING']);
    const demo: PhotoItem[] = [
      {
        id: 'demo-1',
        name: 'demo-1',
        objectUrl: false,
        src: demoPhoto('#efe6d6', '#cdb99b', '#f4eee3'),
      },
      {
        id: 'demo-2',
        name: 'demo-2',
        objectUrl: false,
        src: demoPhoto('#e6dfcf', '#b9a37f', '#e9dfcb'),
      },
      {
        id: 'demo-3',
        name: 'demo-3',
        objectUrl: false,
        src: demoPhoto('#dfe4d6', '#a9b196', '#ece5d3'),
      },
    ];
    this.photos.set(demo);
    this.coverId.set('demo-1');
    this.galleryIds.set(['demo-2', 'demo-3']);
  }

  /* ---------------- generic field helpers ---------------- */

  showError(name: FieldName): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted());
  }

  /** Handle errors show immediately for a taken handle, otherwise after touch/submit. */
  get slugError(): 'required' | 'format' | 'taken' | null {
    const c = this.form.controls.slug;
    if (c.hasError('taken') || this.slugTaken()) return 'taken';
    if (!(c.touched || this.submitted())) return null;
    if (c.hasError('required')) return 'required';
    if (c.hasError('slugFormat')) return 'format';
    return null;
  }

  /* ---------------- handle ---------------- */

  onSlugInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const cleaned = input.value.toLowerCase().replace(/\s+/g, '-');
    if (cleaned !== input.value) {
      input.value = cleaned;
      this.form.controls.slug.setValue(cleaned);
    }
    this.slugManual = cleaned.length > 0;
    if (!this.slugManual) this.form.controls.slug.setValue(slugify(this.form.controls.name.value));
  }

  applySuggestion(): void {
    const s = this.suggestion();
    if (!s) return;
    this.slugManual = true;
    this.form.controls.slug.setValue(s);
    this.form.controls.slug.markAsTouched();
  }

  /* ---------------- categories ---------------- */

  toggleCategory(category: BusinessCategory): void {
    if (this.categoryLocked()) return;
    this.selectedCategory.update((current) => (current?.id === category.id ? null : category));
  }

  /* ---------------- tags ---------------- */

  tagLabel(tag: string): string {
    return this.tagLabels()[tag] ?? tag;
  }

  openTags(): void {
    this.tagOpen.set(true);
  }

  onTagInput(event: Event): void {
    this.tagQuery.set((event.target as HTMLInputElement).value);
    this.tagActive.set(0);
    this.tagOpen.set(true);
  }

  addTag(tag: string): void {
    if (!this.tags().includes(tag)) {
      this.tags.update((list) => [...list, tag]);
    }
    this.resetTagInput();
  }

  addCustomTag(label: string): void {
    const clean = label.trim().slice(0, 30);
    if (!clean) return;
    this.addTag(clean);
  }

  removeTag(tag: string): void {
    this.tags.update((list) => list.filter((t) => t !== tag));
  }

  private resetTagInput(): void {
    this.tagQuery.set('');
    this.tagActive.set(0);
    const input = this.host.nativeElement.querySelector<HTMLInputElement>('#tag-search');
    if (input) {
      input.value = '';
      input.focus();
    }
  }

  onTagKeydown(event: KeyboardEvent): void {
    const count = this.tagOptionCount();
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        this.tagOpen.set(true);
        if (count) this.tagActive.set((this.tagActive() + 1) % count);
        break;
      case 'ArrowUp':
        event.preventDefault();
        if (count) this.tagActive.set((this.tagActive() - 1 + count) % count);
        break;
      case 'Enter': {
        event.preventDefault();
        this.chooseTagAt(this.tagActive());
        break;
      }
      case 'Escape':
        this.tagOpen.set(false);
        break;
      case 'Backspace':
        if (!this.tagQuery() && this.tags().length) {
          this.removeTag(this.tags()[this.tags().length - 1]);
        }
        break;
    }
  }

  chooseTagAt(index: number): void {
    const list = this.availableTags();
    if (index < list.length) this.addTag(list[index].id);
    else if (this.customTagCandidate()) this.addCustomTag(this.customTagCandidate()!);
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    const target = event.target as Node;
    const tagBox = this.host.nativeElement.querySelector('.tag-combobox');
    if (tagBox && !tagBox.contains(target)) this.tagOpen.set(false);
  }

  /* ---------------- photos ---------------- */

  onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files) this.addFiles(Array.from(input.files));
    input.value = '';
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragOver.set(false);
    if (event.dataTransfer?.files) this.addFiles(Array.from(event.dataTransfer.files));
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.dragOver.set(true);
  }

  private addFiles(files: File[]): void {
    this.photoError.set(null);
    const added: PhotoItem[] = [];
    for (const file of files) {
      if (!ACCEPTED_TYPES.includes(file.type)) {
        this.photoError.set('type');
        continue;
      }
      if (file.size > MAX_PHOTO_BYTES) {
        this.photoError.set('size');
        continue;
      }
      if (this.photos().length + added.length >= MAX_PHOTOS) {
        this.photoError.set('max');
        break;
      }
      added.push({
        id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
        name: file.name,
        src: URL.createObjectURL(file),
        objectUrl: true,
        file,
      });
    }
    if (!added.length) return;
    this.photos.update((list) => [...list, ...added]);
    this.galleryIds.update((l) => [...l, ...added.map((p) => p.id)].slice(0, 2));
    if (!this.coverId()) this.coverId.set(added[0].id);
  }

  setCover(id: string): void {
    this.coverId.set(id);
    this.galleryIds.update((l) => l.filter((g) => g !== id));
  }

  toggleGallery(id: string): void {
    this.galleryIds.update((l) =>
      l.includes(id) ? l.filter((g) => g !== id) : [...l, id].slice(-2),
    );
  }

  removePhoto(photo: PhotoItem): void {
    if (photo.objectUrl) URL.revokeObjectURL(photo.src);
    this.photos.update((list) => list.filter((p) => p.id !== photo.id));
    this.galleryIds.update((l) => l.filter((g) => g !== photo.id));
    if (this.coverId() === photo.id) this.coverId.set(this.photos()[0]?.id ?? null);
    this.photoError.set(null);
  }

  /* ---------------- phone / timezone ---------------- */

  onPhoneCodeChange(): void {
    this.phoneCodeManual = true;
  }

  onTimezoneChange(): void {
    this.timezoneManual.set(true);
  }

  /* ---------------- navigation between sections ---------------- */

  scrollTo(id: string): void {
    const el = this.doc.getElementById(id);
    if (!el) return;
    const reduce = this.doc.defaultView?.matchMedia('(prefers-reduced-motion: reduce)').matches;
    el.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth', block: 'start' });
    this.activeSection.set(id as SectionId);
  }

  onJump(event: Event): void {
    this.scrollTo((event.target as HTMLSelectElement).value);
  }

  private observeSections(): void {
    if (typeof IntersectionObserver === 'undefined') return;
    const observer = new IntersectionObserver(
      (entries) => {
        const visible = entries
          .filter((e) => e.isIntersecting)
          .sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top)[0];
        if (visible) this.activeSection.set(visible.target.id as SectionId);
      },
      { rootMargin: '-15% 0px -70% 0px' },
    );
    SECTION_IDS.forEach((id) => {
      const el = this.doc.getElementById(id);
      if (el) observer.observe(el);
    });
    this.destroyRef.onDestroy(() => observer.disconnect());
  }

  /* ---------------- submit ---------------- */

  submit(): void {
    this.submitted.set(true);
    this.registered.set(false);
    this.submitError.set(null);
    this.form.markAllAsTouched();

    const category = this.selectedCategory();
    if (this.form.invalid || !category) {
      setTimeout(() => {
        const first = this.host.nativeElement.querySelector<HTMLElement>('[aria-invalid="true"]');
        first?.scrollIntoView({ block: 'center' });
        first?.focus({ preventScroll: true });
      });
      return;
    }

    const { payload, files } = this.toCreateRequest(category.id);
    const v = this.form.getRawValue();
    const formattedAddress = this.previewAddress(v.city, this.currentCountry()?.name ?? v.country);
    const localCoverUrl = this.coverPhoto()?.src ?? null;

    this.summary.set({
      name: payload.name,
      slug: payload.slug,
      address: formattedAddress,
      coverUrl: localCoverUrl,
    });
    this.registrationStatus.set('pending');
    window.scrollTo({ top: 0 });

    if (this.isEditMode()) {
      const existing = this.initialBusiness();
      if (!existing) {
        this.registrationStatus.set('form');
        return;
      }
      const { payload: updatePayload, files: updateFiles } = this.toUpdateRequest(category.id);
      combineLatest([
        this.businessService.updateBusiness(existing.id, updatePayload, updateFiles),
        timer(900),
      ])
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: ([updated]) => {
            this.discoveryService.refresh();
            this.originalSlug.set(updated.slug);
            this.summary.set({
              id: updated.id,
              name: updated.name,
              slug: updated.slug,
              address: formattedAddress,
              coverUrl: updated.thumbnailUrl ?? localCoverUrl,
            });
            this.registered.set(true);
            this.registrationStatus.set('success');
            this.saved.emit(updated);
          },
          error: (err: unknown) => {
            this.registrationStatus.set('form');
            const message = this.extractErrorMessage(err);
            if (message.toLowerCase().includes('slug')) {
              this.setSlugTakenState(true);
            }
            this.submitError.set(message);
          },
        });
      return;
    }

    combineLatest([this.businessService.createBusiness(payload, files), timer(1500)])
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ([created]) => {
          this.discoveryService.refresh();
          this.summary.set({
            id: created.id,
            name: created.name,
            slug: created.slug,
            address: formattedAddress,
            coverUrl: created.thumbnailUrl ?? localCoverUrl,
          });
          this.registered.set(true);
          this.registrationStatus.set('success');
        },
        error: (err: unknown) => {
          this.registrationStatus.set('form');
          const message = this.extractErrorMessage(err);
          if (message.toLowerCase().includes('slug')) {
            this.setSlugTakenState(true);
          }
          this.submitError.set(message);
        },
      });
  }

  private toUpdateRequest(categoryId: number): {
    payload: UpdateBusinessRequest;
    files: File[];
  } {
    const v = this.form.getRawValue();
    const allPhotos = this.photos();
    const existingPhotos = allPhotos.filter((p) => !(p.file instanceof File));
    const uploadablePhotos = allPhotos.filter(
      (p): p is PhotoItem & { file: File } => p.file instanceof File,
    );

    const existingPhotoUrls = existingPhotos
      .map((p) => toRelativeAssetUrl(p.src))
      .filter((url): url is string => Boolean(url));

    const cover = this.coverPhoto();
    let coverPhotoUrl: string | null = null;
    let coverPhotoIndex: number | null = null;

    if (cover) {
      if (cover.file instanceof File) {
        const idx = uploadablePhotos.findIndex((p) => p.id === cover.id);
        coverPhotoIndex = idx >= 0 ? idx : null;
      } else {
        coverPhotoUrl = toRelativeAssetUrl(cover.src);
      }
    }

    return {
      payload: {
        name: v.name.trim(),
        slug: v.slug.trim(),
        description: v.description.trim() || null,
        categoryId,
        location: this.location(),
        phone: this.phonePayload() || null,
        email: v.email.trim(),
        timezone: v.timezone,
        tags: this.tags(),
        existingPhotoUrls,
        coverPhotoUrl,
        coverPhotoIndex,
      },
      files: uploadablePhotos.map((p) => p.file),
    };
  }

  private extractErrorMessage(err: unknown): string {
    const body =
      err instanceof ApiError ? err.body : err instanceof HttpErrorResponse ? err.error : null;

    if (typeof body === 'object' && body !== null) {
      const record = body as Record<string, unknown>;
      const fieldErrors =
        typeof record['fieldErrors'] === 'string' ? record['fieldErrors'].trim() : '';
      const apiMsg = typeof record['message'] === 'string' ? record['message'].trim() : '';

      if (fieldErrors) {
        return apiMsg ? `${apiMsg} (${fieldErrors})` : fieldErrors;
      }
      if (apiMsg) {
        return apiMsg;
      }
    }

    if (err instanceof ApiError && err.message.trim() && !err.message.startsWith('ERRORS.')) {
      return err.message.trim();
    }

    return this.transloco.translate('ERRORS.GENERIC');
  }

  private toCreateRequest(categoryId: number): {
    payload: CreateBusinessRequest;
    files: File[];
  } {
    const v = this.form.getRawValue();
    const uploadablePhotos = this.photos().filter(
      (p): p is PhotoItem & { file: File } => p.file instanceof File,
    );
    const cover = this.coverPhoto();
    const coverIdx = cover ? uploadablePhotos.findIndex((p) => p.id === cover.id) : -1;

    return {
      payload: {
        name: v.name.trim(),
        slug: v.slug.trim(),
        description: v.description.trim() || null,
        categoryId,
        location: this.location(),
        phone: this.phonePayload() || null,
        email: v.email.trim(),
        timezone: v.timezone,
        tags: this.tags(),
        coverPhotoIndex: uploadablePhotos.length === 0 ? null : coverIdx >= 0 ? coverIdx : 0,
      },
      files: uploadablePhotos.map((p) => p.file),
    };
  }
}
