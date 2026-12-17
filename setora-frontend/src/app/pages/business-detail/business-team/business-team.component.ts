import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { TeamMember } from '../../../core/ui-models/business-detail-view.model';

@Component({
  selector: 'app-business-team',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './business-team.component.html',
  styleUrl: './business-team.component.css',
})
export class BusinessTeamComponent {
  readonly members = input<TeamMember[]>([]);
  readonly viewServices = output<TeamMember>();

  initials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((w) => w[0].toUpperCase())
      .join('');
  }
}
