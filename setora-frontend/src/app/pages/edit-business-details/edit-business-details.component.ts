import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { toSignal } from '@angular/core/rxjs-interop';
import { map } from 'rxjs';
import { BusinessService } from '../../core/services/business.service';

@Component({
  selector: 'app-edit-business-details',
  standalone: true,
  imports: [TranslocoModule, RouterLink],
  templateUrl: './edit-business-details.component.html',
  styleUrl: './edit-business-details.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EditBusinessDetailsComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly businessService = inject(BusinessService);

  readonly business = this.businessService.current;

  readonly businessId = toSignal(
      this.route.paramMap.pipe(map((p) => p.get('id')))
  );
}