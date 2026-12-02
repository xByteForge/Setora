import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { GoogleMap, MapMarker } from '@angular/google-maps';
import { TranslocoModule } from '@ngneat/transloco';
import { GoogleMapsLoaderService, LatLng } from '../../../core/services/maps-loader.service';

@Component({
  selector: 'app-business-location-map',
  standalone: true,
  imports: [GoogleMap, MapMarker, TranslocoModule],
  templateUrl: './business-location-map.component.html',
  styleUrl: './business-location-map.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessLocationMapComponent implements OnInit {
  private readonly mapsLoader = inject(GoogleMapsLoaderService);
  private readonly mapRef = viewChild(GoogleMap);

  readonly cityCenter = input.required<LatLng>();
  readonly geocodeQuery = input<string>('');
  readonly countryCode = input<string>('RO');
  readonly markerTitle = input<string>('');

  readonly coordinatesChange = output<LatLng>();

  readonly mapsReady = signal(false);
  readonly adjusting = signal(false);
  readonly zoom = signal(13);
  readonly mapCenter = signal<LatLng>({ lat: 44.447, lng: 26.098 });
  readonly coordinates = signal<LatLng>({ lat: 44.447, lng: 26.098 });

  private userDraggedPin = false;

  readonly mapOptions: google.maps.MapOptions = {
    streetViewControl: false,
    mapTypeControl: false,
    fullscreenControl: false,
    clickableIcons: false,
  };

  readonly markerOptions = computed<google.maps.MarkerOptions>(() => ({
    draggable: this.adjusting(),
  }));

  constructor() {
    // Recenter when the user picks a different city
    effect(() => {
      const center = this.cityCenter();
      this.userDraggedPin = false;
      this.zoom.set(13);
      this.mapCenter.set(center);
      this.setCoordinates(center);
    });

    // Debounced forward-geocoding when street address or postal code changes
    effect((onCleanup) => {
      const query = this.geocodeQuery().trim();
      const country = this.countryCode();
      if (query.length < 4 || untracked(() => this.userDraggedPin)) return;

      let cancelled = false;

      const timer = setTimeout(async () => {
        const hit = await this.mapsLoader.geocode(query, country);
        if (cancelled || !hit || this.userDraggedPin) return;
        this.mapCenter.set(hit);
        this.zoom.set(16);
        this.setCoordinates(hit);
      }, 600);

      onCleanup(() => {
        cancelled = true;
        clearTimeout(timer);
      });
    });
  }

  async ngOnInit(): Promise<void> {
    const ok = await this.mapsLoader.load();
    this.mapsReady.set(ok);
  }

  toggleAdjust(): void {
    this.adjusting.update((v) => !v);
  }

  onZoomChanged(): void {
    const current = this.mapRef()?.getZoom();
    if (current !== undefined && current !== this.zoom()) {
      this.zoom.set(current);
    }
  }

  onMarkerDragEnd(event: google.maps.MapMouseEvent): void {
    if (!event.latLng) return;
    this.userDraggedPin = true;
    this.setCoordinates({ lat: event.latLng.lat(), lng: event.latLng.lng() });
  }

  onMapClick(event: google.maps.MapMouseEvent): void {
    if (!this.adjusting() || !event.latLng) return;
    this.userDraggedPin = true;
    this.setCoordinates({ lat: event.latLng.lat(), lng: event.latLng.lng() });
  }

  private setCoordinates(coords: LatLng): void {
    this.coordinates.set(coords);
    this.coordinatesChange.emit(coords);
  }
}
