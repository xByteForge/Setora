import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { ServiceOffer } from '../../../core/ui-models/business-detail-view.model';

@Component({
  selector: 'app-business-services',
  standalone: true,
  imports: [TranslocoModule],
  templateUrl: './business-services.component.html',
  styleUrl: './business-services.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessServicesComponent {
  readonly services = input<ServiceOffer[]>([]);
  readonly choose = output<ServiceOffer>();
  readonly query = signal('');

  readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    return q ? this.services().filter((s) => s.name.toLowerCase().includes(q)) : this.services();
  });
}
