import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideMail, LucideMapPin, LucidePhone } from '@lucide/angular';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';


@Component({
  selector: 'app-business-info',
  standalone: true,
  imports: [TranslocoModule, LucideMail, LucidePhone, LucideMapPin],
  templateUrl: './business-info.component.html',
  styleUrl: './business-info.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessInfoComponent {
  readonly business = input.required<BusinessDetail>();
}