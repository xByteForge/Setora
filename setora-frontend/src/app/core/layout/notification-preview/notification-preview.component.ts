import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideArrowRight } from '@lucide/angular';

import { NotificationIconComponent } from '../notification-icon/notification-icon.component';
import { NotificationService } from '../../services/notifcations.service';

@Component({
  selector: 'app-notification-preview',
  standalone: true,
  imports: [TranslocoModule, DatePipe, RouterLink, LucideArrowRight, NotificationIconComponent],
  templateUrl: './notification-preview.component.html',
  styleUrl: './notification-preview.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationPreviewComponent {
  readonly notifications = inject(NotificationService);
  readonly closed = output<void>();
}