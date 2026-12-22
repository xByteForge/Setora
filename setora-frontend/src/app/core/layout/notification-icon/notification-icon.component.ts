import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import {
  LucideBell,
  LucideCalendarCog,
  LucideCalendarPlus,
  LucideCalendarX,
  LucideHistory,
  LucideStar,
  LucideUndo2,
  LucideUserPlus,
} from '@lucide/angular';
import { iconFor } from '../../ui-models/notifications.model';


@Component({
  selector: 'app-notification-icon',
  standalone: true,
  imports: [
    LucideBell,
    LucideCalendarCog,
    LucideCalendarPlus,
    LucideCalendarX,
    LucideHistory,
    LucideStar,
    LucideUndo2,
    LucideUserPlus,
  ],
  template: `
    @switch (icon()) {
      @case ('star') { <svg lucideStar [size]="16" aria-hidden="true"></svg> }
      @case ('calendar-plus') { <svg lucideCalendarPlus [size]="16" aria-hidden="true"></svg> }
      @case ('calendar-edit') { <svg lucideCalendarCog [size]="16" aria-hidden="true"></svg> }
      @case ('calendar-x') { <svg lucideCalendarX [size]="16" aria-hidden="true"></svg> }
      @case ('bell') { <svg lucideBell [size]="16" aria-hidden="true"></svg> }
      @case ('user-plus') { <svg lucideUserPlus [size]="16" aria-hidden="true"></svg> }
      @case ('undo') { <svg lucideUndo2 [size]="16" aria-hidden="true"></svg> }
      @default { <svg lucideHistory [size]="16" aria-hidden="true"></svg> }
    }
  `,
  styles: [
    `
      :host {
        display: grid;
        place-items: center;
        width: 32px;
        height: 32px;
        flex-shrink: 0;
        border: 1px solid var(--control-border);
        border-radius: 50%;
        background: var(--paper);
        color: var(--accent-text);
      }
    `,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationIconComponent {
  readonly kind = input.required<string>();
  readonly icon = computed(() => iconFor(this.kind()));
}