import { ChangeDetectionStrategy, Component, effect, input, output, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { BusinessListItem } from '../../../core/ui-models/business-list-item.model';
import { BusinessCardComponent } from '../business-card/business-card.component';

@Component({
  selector: 'app-business-list',
  standalone: true,
  imports: [BusinessCardComponent, TranslocoModule],
  templateUrl: './business-list.component.html',
  styleUrl: './business-list.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessListComponent {
  readonly items = input.required<BusinessListItem[]>();
  /** O singură coloană (când panoul de filtre e deschis). */
  readonly single = input(false);
  readonly view = output<number>();

  readonly animationRun = signal(0);

  private animationCounter = 0;

  readonly showSaved = input(false);
  readonly toggleSaved = output<number>();

  constructor() {
    effect(() => {
      this.items();
      this.animationRun.set(++this.animationCounter);
    });
  }
}
