import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { TeamMember } from '../../../core/ui-models/business-detail-view.model';


@Component({
  selector: 'app-business-team',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (members().length > 0) {
      <section class="section">
        <h2>{{ 'BUSINESS_DETAIL.TEAM' | transloco }}</h2>
        <p class="sub">{{ 'BUSINESS_DETAIL.TEAM_SUBTITLE' | transloco }}</p>

        <div class="grid">
          @for (m of members(); track m.id) {
            <article class="card">
              <div class="head">
                @if (m.avatarUrl) {
                  <img [src]="m.avatarUrl" alt="" class="avatar" />
                } @else {
                  <span class="avatar avatar--init" aria-hidden="true">{{ initials(m.name) }}</span>
                }
                <div>
                  <h3>{{ m.name }}</h3>
                  <p class="role">{{ m.roleLabel }}</p>
                </div>
              </div>

              <p class="bio">{{ m.bio }}</p>
              @if (m.yearsOfExperience !== null) {
                <p class="exp">{{ 'BUSINESS_DETAIL.YEARS' | transloco: { years: m.yearsOfExperience } }}</p>
              }

              <button type="button" class="secondary" (click)="viewServices.emit(m)">
                {{ 'BUSINESS_DETAIL.VIEW_SERVICES' | transloco }}
              </button>
            </article>
          }
        </div>
      </section>
    }
  `,
  styles: [`
    .section { display: flex; flex-direction: column; gap: 8px; }
    h2 { margin: 0; font-size: 24px; }
    .sub { margin: 0 0 8px; color: var(--text-secondary); }
    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 16px; }
    .card {
      display: flex; flex-direction: column; gap: 12px; padding: 16px;
      border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper);
    }
    .head { display: flex; gap: 12px; align-items: center; }
    .avatar { width: 48px; height: 48px; border-radius: 50%; object-fit: cover; }
    .avatar--init { display: grid; place-items: center; background: var(--mint-wash); color: var(--accent-text); font-weight: 700; }
    h3 { margin: 0; font-size: 16px; }
    .role { margin: 2px 0 0; color: var(--accent-text); font-size: 14px; }
    .bio, .exp { margin: 0; color: var(--text-secondary); font-size: 14px; }

    .secondary {
      align-self: flex-start; height: 36px; padding: 0 16px; margin-top: auto;
      border: 1px solid var(--control-border); border-radius: 8px;
      background: var(--paper); color: var(--ink); font: inherit; font-size: 14px; font-weight: 700;
      cursor: pointer;
      transition: background-color 160ms cubic-bezier(0.2, 0, 0, 1), transform 120ms cubic-bezier(0.2, 0, 0, 1),
        box-shadow 160ms cubic-bezier(0.2, 0, 0, 1);
    }
    .secondary:hover { background: var(--mint-wash); color: var(--accent-text); border-color: var(--brand-mint); }
    .secondary:active { transform: scale(0.97); }
    .secondary:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }
  `],
})
export class BusinessTeamComponent {
  readonly members = input<TeamMember[]>([]);
  readonly viewServices = output<TeamMember>();

  initials(name: string): string {
    return name.split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join('');
  }
}