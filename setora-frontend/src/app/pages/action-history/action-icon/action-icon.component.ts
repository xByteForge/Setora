import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import {
  LucideArrowRightLeft,
  LucideCalendarCog,
  LucideCalendarPlus,
  LucideCalendarX,
  LucideHistory,
  LucideSquarePlus,
  LucideSquareX,
  LucideStar,
  LucideUndo2,
  LucideUserPlus,
  LucideUserX,
} from '@lucide/angular';
import { ActionIconName } from '../../../core/ui-models/action-history.model';

@Component({
  selector: 'app-action-icon',
  standalone: true,
  imports: [
    LucideArrowRightLeft,
    LucideCalendarPlus,
    LucideCalendarX,
    LucideHistory,
    LucideSquarePlus,
    LucideSquareX,
    LucideStar,
    LucideUndo2,
    LucideUserPlus,
    LucideUserX,
    LucideCalendarCog,
  ],
  templateUrl: './action-icon.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActionIconComponent {
  readonly icon = input.required<ActionIconName>();
}
