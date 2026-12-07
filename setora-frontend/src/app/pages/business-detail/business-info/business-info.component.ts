import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { GoogleMap, MapMarker } from '@angular/google-maps';
import { TranslocoModule } from '@ngneat/transloco';
import {
  LucideMail,
  LucideMapPin,
  LucideMaximize2,
  LucideMinimize2,
  LucidePhone,
  LucideX,
} from '@lucide/angular';
import { GoogleMapsLoaderService, LatLng } from '../../../core/services/maps-loader.service';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';

@Component({
  selector: 'app-business-info',
  standalone: true,
  imports: [
    TranslocoModule,
    LucideMail,
    LucidePhone,
    LucideMapPin,
    LucideMaximize2,
    LucideMinimize2,
    LucideX,
    GoogleMap,
    MapMarker,
  ],
  templateUrl: './business-info.component.html',
  styleUrl: './business-info.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessInfoComponent implements OnInit {
  private readonly mapsLoader = inject(GoogleMapsLoaderService);

  readonly business = input.required<BusinessDetail>();

  readonly mapsReady = signal(false);
  readonly expanded = signal(false);
  readonly resolvedCoords = signal<LatLng | null>(null);

  readonly coords = computed<LatLng | null>(() => {
    const loc = this.business().location as {
      lat?: number | null;
      lng?: number | null;
      latitude?: number | null;
      longitude?: number | null;
    };
    const lat = loc.lat ?? loc.latitude;
    const lng = loc.lng ?? loc.longitude;
    if (typeof lat === 'number' && typeof lng === 'number') {
      return { lat, lng };
    }
    return this.resolvedCoords();
  });

  readonly mapOptions: google.maps.MapOptions = {
    streetViewControl: false,
    mapTypeControl: false,
    fullscreenControl: false,
    clickableIcons: false,
  };

  readonly markerOptions: google.maps.MarkerOptions = {
    draggable: false,
  };

  constructor() {
    effect((onCleanup) => {
      const biz = this.business();
      const address = biz.location?.address?.trim();
      this.resolvedCoords.set(null);

      const loc = biz.location as {
        lat?: number | null;
        lng?: number | null;
        latitude?: number | null;
        longitude?: number | null;
      };
      const hasExplicitCoords =
        typeof (loc.lat ?? loc.latitude) === 'number' &&
        typeof (loc.lng ?? loc.longitude) === 'number';

      if (!this.mapsReady() || hasExplicitCoords || !address) return;

      let cancelled = false;
      this.mapsLoader.geocode(address, 'RO').then((hit) => {
        if (!cancelled && hit) {
          this.resolvedCoords.set(hit);
        }
      });

      onCleanup(() => {
        cancelled = true;
      });
    });
  }

  async ngOnInit(): Promise<void> {
    const ok = await this.mapsLoader.load();
    this.mapsReady.set(ok);
  }

  toggleExpanded(): void {
    this.expanded.update((v) => !v);
  }
}
