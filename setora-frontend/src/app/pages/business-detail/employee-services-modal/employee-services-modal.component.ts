import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { ModalComponent } from '../../../core/layout/modal/modal.component';
import { TeamMember, ServiceOffer } from '../../../core/ui-models/business-detail-view.model';


@Component({
  selector: 'app-employee-services-modal',
  standalone: true,
  imports: [TranslocoModule, ModalComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [title]="'BUSINESS_DETAIL.SERVICES_MODAL_TITLE' | transloco: { name: employee().name }"
      (closed)="closed.emit()"
    >
      @if (list().length === 0) {
        <p class="empty">{{ 'BUSINESS_DETAIL.SERVICES_MODAL_EMPTY' | transloco }}</p>
      }

      <ul class="list">
        @for (s of list(); track s.id) {
          <li class="item">
            <div class="info">
              <h3>{{ s.name }}</h3>
              <p class="desc">{{ s.description }}</p>
            </div>
            <div class="right">
              <strong>{{ 'BUSINESS_DETAIL.PRICE' | transloco: { price: s.price } }}</strong>
              <span class="meta">{{ 'BUSINESS_DETAIL.DURATION' | transloco: { minutes: s.durationMinutes } }}</span>
            </div>
          </li>
        }
      </ul>
    </app-modal>
  `,
  styles: [`
    .list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; }
    .item {
      display: flex; justify-content: space-between; gap: 16px; padding: 14px 0;
      border-bottom: 1px solid var(--border-color);
    }
    .item:last-child { border-bottom: 0; }
    .info { min-width: 0; }
    h3 { margin: 0; font-size: 15px; }
    .desc { margin: 4px 0 0; color: var(--text-secondary); font-size: 14px; }
    .right { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; flex-shrink: 0; font-size: 14px; }
    .meta { color: var(--text-secondary); font-size: 13px; }
    .empty { color: var(--text-secondary); }
  `],
})
export class EmployeeServicesModalComponent {
  readonly employee = input.required<TeamMember>();
  readonly services = input.required<ServiceOffer[]>();
  readonly closed = output<void>();

  readonly list = computed(() =>
    this.services().filter((s) => s.employees.some((e) => e.id === this.employee().id)),
  );
}