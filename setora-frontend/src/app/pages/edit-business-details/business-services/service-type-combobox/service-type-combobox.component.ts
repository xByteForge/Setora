import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  computed,
  forwardRef,
  inject,
  input,
  signal,
} from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideChevronDown, LucidePlus } from '@lucide/angular';
import type { ServiceType } from '../../../../core/models/service-type.model';
import { normalizeText } from '../../../../core/services/location-data.service';

export interface ServiceTypeSelection {
  id: number | null;
  name: string;
}

const MIN_TYPE_LENGTH = 2;
const MAX_TYPE_LENGTH = 100;

function collapseSpaces(value: string): string {
  return value.trim().replace(/\s+/g, ' ');
}

@Component({
  selector: 'app-service-type-combobox',
  standalone: true,
  imports: [TranslocoModule, LucideChevronDown, LucidePlus],
  templateUrl: './service-type-combobox.component.html',
  styleUrl: './service-type-combobox.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => ServiceTypeComboboxComponent),
      multi: true,
    },
  ],
})
export class ServiceTypeComboboxComponent implements ControlValueAccessor {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly serviceTypes = input<ServiceType[]>([]);
  readonly loading = input(false);
  readonly placeholder = input('');
  readonly invalid = input(false);
  readonly inputId = input('service-type');

  readonly query = signal('');
  readonly selectedId = signal<number | null>(null);
  readonly open = signal(false);
  readonly activeIndex = signal(0);
  readonly formDisabled = signal(false);
  private readonly filtering = signal(false);

  readonly isDisabled = computed(() => this.loading() || this.formDisabled());

  readonly normalizedQuery = computed(() => collapseSpaces(this.query()));

  readonly exactMatch = computed<ServiceType | null>(() => {
    const norm = normalizeText(this.normalizedQuery());
    if (!norm) return null;
    return this.serviceTypes().find((t) => normalizeText(t.name) === norm) ?? null;
  });

  readonly filteredTypes = computed<ServiceType[]>(() => {
    const list = this.serviceTypes();
    const cleaned = this.normalizedQuery();
    if (!cleaned) return list;
    if (!this.filtering() && this.selectedId() !== null) return list;

    const normQuery = normalizeText(cleaned);
    const tokens = normQuery.split(' ').filter(Boolean);

    const scored: { item: ServiceType; rank: number }[] = [];
    for (const item of list) {
      const normName = normalizeText(item.name);
      if (normName === normQuery) {
        scored.push({ item, rank: 0 });
      } else if (normName.startsWith(normQuery)) {
        scored.push({ item, rank: 1 });
      } else if (normName.includes(normQuery)) {
        scored.push({ item, rank: 2 });
      } else if (tokens.length > 1 && tokens.every((token) => normName.includes(token))) {
        scored.push({ item, rank: 3 });
      }
    }

    scored.sort((a, b) => a.rank - b.rank || a.item.name.localeCompare(b.item.name));
    return scored.map((entry) => entry.item);
  });

  readonly canCreateNew = computed(() => {
    const cleaned = this.normalizedQuery();
    return (
      cleaned.length >= MIN_TYPE_LENGTH &&
      cleaned.length <= MAX_TYPE_LENGTH &&
      this.exactMatch() === null
    );
  });

  readonly isPendingNew = computed(() => this.selectedId() === null && this.canCreateNew());

  readonly totalOptions = computed(
    () => this.filteredTypes().length + (this.canCreateNew() ? 1 : 0),
  );

  private onChange: (value: ServiceTypeSelection | null) => void = () => {
    // registered via registerOnChange
  };
  private onTouched: () => void = () => {
    // registered via registerOnTouched
  };

  writeValue(value: ServiceTypeSelection | null): void {
    this.query.set(value?.name ?? '');
    this.selectedId.set(value?.id ?? null);
    this.filtering.set(false);
    this.open.set(false);
  }

  registerOnChange(fn: (value: ServiceTypeSelection | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.formDisabled.set(isDisabled);
  }

  openList(): void {
    if (this.isDisabled()) return;
    this.filtering.set(false);
    this.activeIndex.set(0);
    this.open.set(true);
  }

  onInput(event: Event): void {
    const raw = (event.target as HTMLInputElement).value;
    this.query.set(raw);
    this.filtering.set(true);
    this.activeIndex.set(0);
    this.open.set(true);
    this.emitCurrentQuery();
  }

  selectExisting(type: ServiceType): void {
    this.query.set(type.name);
    this.selectedId.set(type.id);
    this.filtering.set(false);
    this.onChange({ id: type.id, name: type.name });
    this.onTouched();
    this.open.set(false);
  }

  selectCreateNew(): void {
    const cleaned = this.normalizedQuery();
    if (!cleaned) return;
    this.query.set(cleaned);
    this.selectedId.set(null);
    this.filtering.set(false);
    this.onChange({ id: null, name: cleaned });
    this.onTouched();
    this.open.set(false);
  }

  onBlur(event: FocusEvent): void {
    this.onTouched();
    this.filtering.set(false);
    const nextFocused = event.relatedTarget as Node | null;
    if (!nextFocused || !this.host.nativeElement.contains(nextFocused)) {
      this.open.set(false);
    }

    const exact = this.exactMatch();
    if (exact) {
      if (this.selectedId() !== exact.id || this.query() !== exact.name) {
        this.query.set(exact.name);
        this.selectedId.set(exact.id);
        this.onChange({ id: exact.id, name: exact.name });
      }
      return;
    }

    const cleaned = this.normalizedQuery();
    if (cleaned !== this.query()) {
      this.query.set(cleaned);
    }
    this.selectedId.set(null);
    this.onChange(cleaned ? { id: null, name: cleaned } : null);
  }

  onKeydown(event: KeyboardEvent): void {
    const total = this.totalOptions();
    switch (event.key) {
      case 'ArrowDown': {
        event.preventDefault();
        this.open.set(true);
        if (total > 0) {
          this.activeIndex.set((this.activeIndex() + 1) % total);
        }
        break;
      }
      case 'ArrowUp': {
        event.preventDefault();
        if (total > 0) {
          this.activeIndex.set((this.activeIndex() - 1 + total) % total);
        }
        break;
      }
      case 'Enter': {
        if (!this.open()) return;
        const list = this.filteredTypes();
        const idx = this.activeIndex();
        if (idx < list.length) {
          event.preventDefault();
          this.selectExisting(list[idx]);
        } else if (this.canCreateNew() && idx === list.length) {
          event.preventDefault();
          this.selectCreateNew();
        }
        break;
      }
      case 'Escape': {
        if (this.open()) {
          event.preventDefault();
          event.stopPropagation();
          this.open.set(false);
        }
        break;
      }
    }
  }

  private emitCurrentQuery(): void {
    const cleaned = this.normalizedQuery();
    if (!cleaned) {
      this.selectedId.set(null);
      this.onChange(null);
      return;
    }

    const exact = this.exactMatch();
    if (exact) {
      this.selectedId.set(exact.id);
      this.onChange({ id: exact.id, name: exact.name });
    } else {
      this.selectedId.set(null);
      this.onChange({ id: null, name: cleaned });
    }
  }

  @HostListener('document:mousedown', ['$event'])
  onDocumentMousedown(event: MouseEvent): void {
    if (!this.host.nativeElement.contains(event.target as Node)) {
      this.open.set(false);
    }
  }
}
