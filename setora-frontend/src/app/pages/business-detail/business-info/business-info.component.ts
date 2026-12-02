import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';

@Component({
  selector: 'app-business-info',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './business-info.component.html',
  styleUrl: './business-info.component.css',
})
export class BusinessInfoComponent {
  readonly business = input.required<BusinessDetail>();
}