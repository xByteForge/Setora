import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import {
  LucideArrowRightLeft,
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
    LucideArrowRightLeft,
    LucideBell,
    LucideCalendarCog,
    LucideCalendarPlus,
    LucideCalendarX,
    LucideHistory,
    LucideStar,
    LucideUndo2,
    LucideUserPlus,
  ],
  templateUrl: './notification-icon.component.html',
  styleUrl: './notification-icon.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationIconComponent {
  readonly kind = input.required<string>();
  readonly icon = computed(() => iconFor(this.kind()));
}
