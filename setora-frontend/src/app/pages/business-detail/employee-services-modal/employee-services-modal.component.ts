import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { ModalComponent } from '../../../core/layout/modal/modal.component';
import { TeamMember, ServiceOffer } from '../../../core/ui-models/business-detail-view.model';

@Component({
  selector: 'app-employee-services-modal',
  standalone: true,
  imports: [TranslocoModule, ModalComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './employee-services-modal.component.html',
  styleUrl: './employee-services-modal.component.css',
})
export class EmployeeServicesModalComponent {
  readonly employee = input.required<TeamMember>();
  readonly services = input.required<ServiceOffer[]>();
  readonly closed = output<void>();

  readonly list = computed(() =>
    this.services().filter((s) => s.employees.some((e) => e.id === this.employee().id)),
  );
}