import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { User } from '../../../core/models/user.model';

import { UserService } from '../../../core/services/user.service';
import { ThemeService, Theme } from '../../../core/services/theme.service';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { finalize } from 'rxjs';
import { NotificationApi } from '../../../core/api/notifications.api';
import { NotificationPreference,  DELIVERY_CHANNELS,
  NOTIFICATION_KINDS,
 } from '../../../core/ui-models/notifications.model';

export type ThemeMode = 'light' | 'dark';
type PasswordField = 'current' | 'new' | 'confirm';

const passwordsMatchValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const newPassword = group.get('newPassword')?.value;
  const confirmPassword = group.get('confirmPassword')?.value;

  if (!newPassword || !confirmPassword) {
    return null;
  }

  return newPassword === confirmPassword ? null : { passwordMismatch: true };
};

const THEME_OPTIONS: { value: ThemeMode; labelKey: string }[] = [
  { value: 'light', labelKey: 'SETTINGS.APPEARANCE.LIGHT' },
  { value: 'dark', labelKey: 'SETTINGS.APPEARANCE.DARK' },
];

@Component({
  selector: 'app-account-settings',
  imports: [ReactiveFormsModule, TranslocoModule],
  templateUrl: './account-settings.component.html',
  styleUrls: ['../settings-shared.css', './account-settings.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountSettingsComponent {
  private readonly fb = inject(FormBuilder);
  private readonly userService = inject(UserService);
  private readonly themeService = inject(ThemeService);
  private readonly notificationApi = inject(NotificationApi);

  readonly user = input.required<User>();
  readonly openProfile = output<void>();

  readonly themeOptions = THEME_OPTIONS;
  readonly theme = this.themeService.currentTheme;

  readonly showEmailForm = signal(false);
  readonly emailLoading = signal(false);
  readonly emailSuccess = signal(false);
  readonly emailError = signal('');

  readonly passwordLoading = signal(false);
  readonly passwordSuccess = signal(false);
  readonly passwordError = signal('');

  readonly preferences = signal<NotificationPreference[]>([]);
  readonly prefsLoading = signal(true);
  readonly prefsError = signal('');

 readonly kinds = NOTIFICATION_KINDS;
readonly channels = DELIVERY_CHANNELS;

  readonly confirmingDelete = signal(false);
  readonly deleteLoading = signal(false);
  readonly deleteError = signal('');

  readonly visible = signal<Record<PasswordField, boolean>>({
    current: false,
    new: false,
    confirm: false,
  });

  readonly emailForm = this.fb.nonNullable.group({
    newEmail: ['', [Validators.required, Validators.email]],
    confirmEmail: ['', [Validators.required, Validators.email]],
    currentPassword: ['', Validators.required],
  });

  readonly passwordForm = this.fb.nonNullable.group(
    {
      currentPassword: ['', Validators.required],
      newPassword: ['', [Validators.required, Validators.minLength(8)]],
      confirmPassword: ['', Validators.required],
    },
    { validators: passwordsMatchValidator },
  );

  readonly deleteForm = this.fb.nonNullable.group({
    currentPassword: ['', Validators.required],
  });

  constructor() {
    this.notificationApi.getPreferences().subscribe({
      next: (prefs) => {
        this.preferences.set(prefs);
        this.prefsLoading.set(false);
      },
      error: () => {
        this.prefsError.set('Unable to load notification preferences.');
        this.prefsLoading.set(false);
      },
    });
  }

  setTheme(mode: Theme): void {
    this.themeService.currentTheme.set(mode);
  }

  toggleVisible(field: PasswordField): void {
    this.visible.update((v) => ({ ...v, [field]: !v[field] }));
  }

  changeLoginEmail(): void {
    this.emailForm.markAllAsTouched();
    this.emailSuccess.set(false);
    this.emailError.set('');

    if (this.emailForm.invalid) {
      return;
    }

    const { newEmail, confirmEmail, currentPassword } = this.emailForm.getRawValue();

    if (newEmail.trim().toLowerCase() !== confirmEmail.trim().toLowerCase()) {
      this.emailError.set('Email addresses do not match.');
      return;
    }

    if (newEmail.trim().toLowerCase() === this.user().email.toLowerCase()) {
      this.emailError.set('Your new email must be different from your current email.');
      return;
    }

    this.emailLoading.set(true);

    this.userService
      .changeEmail({
        newEmail: newEmail.trim(),
        currentPassword,
      })
      .pipe(finalize(() => this.emailLoading.set(false)))
      .subscribe({
        next: () => {
          this.emailSuccess.set(true);
          this.showEmailForm.set(false);
          this.emailForm.reset();
        },
        error: () => {
          this.emailError.set(
            'Unable to update your email. Please check your password and try again.',
          );
        },
      });
  }

  cancelEmailChange(): void {
    this.showEmailForm.set(false);
    this.emailForm.reset();
    this.emailError.set('');
    this.emailSuccess.set(false);
  }

  changePassword(): void {
    this.passwordForm.markAllAsTouched();
    this.passwordSuccess.set(false);
    this.passwordError.set('');

    if (this.passwordForm.invalid) {
      return;
    }

    const { currentPassword, newPassword, confirmPassword } = this.passwordForm.getRawValue();

    if (newPassword !== confirmPassword) {
      this.passwordError.set('Passwords do not match.');
      return;
    }

    if (currentPassword === newPassword) {
      this.passwordError.set('New password must be different from the current password.');
      return;
    }

    this.passwordLoading.set(true);

    this.userService
      .changePassword({ currentPassword, newPassword })
      .pipe(finalize(() => this.passwordLoading.set(false)))
      .subscribe({
        next: () => {
          this.passwordSuccess.set(true);
          this.passwordForm.reset();
          this.visible.set({
            current: false,
            new: false,
            confirm: false,
          });
        },
        error: () => {
          this.passwordError.set(
            'Unable to change password. Please check your current password and try again.',
          );
        },
      });
  }
isEnabled(kind: string, channel: string): boolean {
  return this.preferences().some((p) => p.kind === kind && p.channel === channel && p.enabled);
}

/** Optimist: schimbarea apare imediat. Lista completă e trimisă; lipsurile devin rânduri noi. */
togglePreference(kind: string, channel: string): void {
  const previous = this.preferences();
  const exists = previous.some((p) => p.kind === kind && p.channel === channel);
  const enabled = !this.isEnabled(kind, channel);

  const updated: NotificationPreference[] = exists
    ? previous.map((p) => (p.kind === kind && p.channel === channel ? { ...p, enabled } : p))
    : [...previous, { kind, channel, enabled }];

  this.prefsError.set('');
  this.preferences.set(updated);

  this.notificationApi.updatePreferences(updated).subscribe({
    next: (saved) => this.preferences.set(saved),
    error: () => {
      this.preferences.set(previous);
      this.prefsError.set('Unable to update notification preferences. Please try again.');
    },
  });
}

  deleteAccount(): void {
    this.deleteForm.markAllAsTouched();
    this.deleteError.set('');

    if (this.deleteForm.invalid) {
      return;
    }

    this.deleteLoading.set(true);

    this.userService
      .deleteAccount()
      .pipe(finalize(() => this.deleteLoading.set(false)))
      .subscribe({
        error: () => {
          this.deleteError.set(
            'Unable to delete your account. Please check your password and try again.',
          );
        },
      });
  }

  cancelDelete(): void {
    this.confirmingDelete.set(false);
    this.deleteForm.reset();
    this.deleteError.set('');
    this.visible.update((v) => ({ ...v, current: false }));
  }
}