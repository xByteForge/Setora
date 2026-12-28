import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, output } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideArrowRight, LucideCheck } from '@lucide/angular';

import { NotificationIconComponent } from '../notification-icon/notification-icon.component';
import { NotificationService } from '../../services/notifcations.service';
import { linkFor, NotificationItem } from '../../ui-models/notifications.model';

@Component({
  selector: 'app-notification-preview',
  standalone: true,
  imports: [
    TranslocoModule,
    DatePipe,
    RouterLink,
    LucideArrowRight,
    LucideCheck,
    NotificationIconComponent,
  ],
  templateUrl: './notification-preview.component.html',
  styleUrl: './notification-preview.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationPreviewComponent {
  readonly notifications = inject(NotificationService);
  readonly closed = output<void>();
  readonly linkFor = linkFor;

  private readonly router = inject(Router);

  markRead(item: NotificationItem): void {
    this.notifications.markRead(item).subscribe();
  }

  open(item: NotificationItem): void {
    const link = linkFor(item);
    if (!link) return;

    this.markRead(item);
    this.closed.emit();
    void this.router.navigateByUrl(link);
  }
}
