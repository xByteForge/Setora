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
  viewChild,
} from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { CdkVirtualScrollViewport, ScrollingModule } from '@angular/cdk/scrolling';
import { IndexedCity, normalizeText } from '../../../core/services/location-data.service';

@Component({
  selector: 'app-city-combobox',
  standalone: true,
  imports: [ScrollingModule],
  templateUrl: './city-combobox.component.html',
  styleUrl: './city-combobox.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => CityComboboxComponent),
      multi: true,
    },
  ],
})
export class CityComboboxComponent implements ControlValueAccessor {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly viewport = viewChild(CdkVirtualScrollViewport);

  readonly cities = input<IndexedCity[]>([]);
  readonly loading = input(false);
  readonly placeholder = input('');
  readonly invalid = input(false);
  readonly inputId = input('city');

  readonly query = signal('');
  readonly open = signal(false);
  readonly activeIndex = signal(0);
  readonly formDisabled = signal(false);
  private readonly filtering = signal(false);

  readonly isDisabled = computed(() => this.loading() || this.formDisabled());

  readonly filteredCities = computed(() => {
    const list = this.cities();
    if (!this.filtering()) return list;
    const raw = this.query().trim().toLowerCase();
    if (!raw) return list;
    const norm = normalizeText(raw);
    return list.filter(
      (c) => c.name.toLowerCase().includes(raw) || c.normalizedName.includes(norm),
    );
  });

  readonly dropdownHeight = computed(() => Math.min(this.filteredCities().length * 38 + 8, 240));

  readonly trackByCity = (_: number, city: IndexedCity): string => city.name;

  private onChange: (value: string) => void = () => {
    // registered via registerOnChange
  };
  private onTouched: () => void = () => {
    // registered via registerOnTouched
  };

  writeValue(value: string | null): void {
    this.query.set(value ?? '');
    this.filtering.set(false);
  }

  registerOnChange(fn: (value: string) => void): void {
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
    const value = (event.target as HTMLInputElement).value;
    this.query.set(value);
    this.filtering.set(true);
    this.onChange(value);
    this.activeIndex.set(0);
    this.open.set(true);
    this.viewport()?.scrollToIndex(0);
  }

  select(name: string): void {
    this.query.set(name);
    this.filtering.set(false);
    this.onChange(name);
    this.onTouched();
    this.open.set(false);
  }

  onBlur(): void {
    this.onTouched();
    this.filtering.set(false);
    const normalized = normalizeText(this.query());
    if (!normalized) return;
    const exact = this.cities().find((c) => c.normalizedName === normalized);
    if (exact && exact.name !== this.query()) {
      this.select(exact.name);
    }
  }

  onKeydown(event: KeyboardEvent): void {
    const list = this.filteredCities();
    switch (event.key) {
      case 'ArrowDown': {
        event.preventDefault();
        this.open.set(true);
        if (list.length) {
          const next = (this.activeIndex() + 1) % list.length;
          this.activeIndex.set(next);
          this.viewport()?.scrollToIndex(next);
        }
        break;
      }
      case 'ArrowUp': {
        event.preventDefault();
        if (list.length) {
          const prev = (this.activeIndex() - 1 + list.length) % list.length;
          this.activeIndex.set(prev);
          this.viewport()?.scrollToIndex(prev);
        }
        break;
      }
      case 'Enter':
        if (this.open() && list[this.activeIndex()]) {
          event.preventDefault();
          this.select(list[this.activeIndex()].name);
        }
        break;
      case 'Escape':
        this.open.set(false);
        break;
    }
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.host.nativeElement.contains(event.target as Node)) {
      this.open.set(false);
    }
  }
}
