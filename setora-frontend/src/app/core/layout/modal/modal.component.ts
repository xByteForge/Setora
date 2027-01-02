import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  input,
  OnDestroy,
  output,
  viewChild,
} from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideX } from '@lucide/angular';

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'textarea:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',');

@Component({
  selector: 'app-modal',
  standalone: true,
  imports: [TranslocoModule, LucideX],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="backdrop" (click)="onBackdrop()"></div>
    <div
      #dialogEl
      class="dialog"
      role="dialog"
      aria-modal="true"
      tabindex="-1"
      [attr.aria-label]="title()"
    >
      <header class="head">
        <h2>{{ title() }}</h2>
        @if (closable()) {
          <button
            type="button"
            class="close"
            (click)="closed.emit()"
            [attr.aria-label]="'BUSINESS_DETAIL.CLOSE' | transloco"
          >
            <svg lucideX [size]="18" aria-hidden="true"></svg>
          </button>
        }
      </header>
      <div class="body">
        <ng-content />
      </div>
    </div>
  `,
  styles: [
    `
      *,
      *::before,
      *::after {
        box-sizing: border-box;
      }
      :host {
        position: fixed;
        inset: 0;
        z-index: 300;
        box-sizing: border-box;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 16px;
        font-family: Arimo, Arial, Helvetica, sans-serif;
      }
      .backdrop {
        position: absolute;
        inset: 0;
        background: rgb(0 0 0 / 0.55);
      }
      .dialog {
        position: relative;
        width: min(560px, 100%);
        max-width: 100%;
        max-height: min(85vh, 760px);
        min-width: 0;
        display: flex;
        flex-direction: column;
        background: var(--paper);
        color: var(--ink);
        border: 1px solid var(--border-color);
        border-radius: 16px;
        box-shadow: 0 24px 64px #00000055;
        animation: modal-in 180ms cubic-bezier(0.2, 0, 0, 1);
      }
      .dialog:focus {
        outline: none;
      }
      .head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        padding: 20px 24px 12px;
      }
      h2 {
        margin: 0;
        font-size: 20px;
      }
      .close {
        width: 36px;
        height: 36px;
        display: grid;
        place-items: center;
        border: 0;
        border-radius: 8px;
        background: transparent;
        color: var(--text-secondary);
        cursor: pointer;
        transition:
          background-color 120ms,
          color 120ms,
          transform 120ms;
      }
      .close:hover {
        background: var(--mint-wash);
        color: var(--accent-text);
      }
      .close:active {
        transform: scale(0.94);
      }
      .close:focus-visible {
        outline: 2px solid var(--focus);
        outline-offset: 2px;
      }
      .body {
        padding: 8px 24px 24px;
        overflow-y: auto;
      }
      @keyframes modal-in {
        from {
          opacity: 0;
          transform: translateY(12px) scale(0.98);
        }
        to {
          opacity: 1;
          transform: none;
        }
      }
      @media (prefers-reduced-motion: reduce) {
        .dialog {
          animation: none;
        }
      }
    `,
  ],
})
export class ModalComponent implements AfterViewInit, OnDestroy {
  readonly title = input.required<string>();
  readonly closable = input(true);
  readonly closeOnBackdrop = input(true);
  readonly closed = output<void>();

  private readonly dialogRef = viewChild<ElementRef<HTMLElement>>('dialogEl');
  private readonly previousFocus: HTMLElement | null =
    typeof document !== 'undefined' && document.activeElement instanceof HTMLElement
      ? document.activeElement
      : null;

  ngAfterViewInit(): void {
    const dialog = this.dialogRef()?.nativeElement;
    if (!dialog) return;
    const focusables = this.getFocusableElements(dialog);
    const preferred = focusables.find((el) => !el.classList.contains('close')) ?? focusables[0];
    (preferred ?? dialog).focus();
  }

  ngOnDestroy(): void {
    if (this.previousFocus && this.previousFocus.isConnected) {
      this.previousFocus.focus();
    }
  }

  onBackdrop(): void {
    if (this.closable() && this.closeOnBackdrop()) this.closed.emit();
  }

  @HostListener('document:keydown.escape')
  onEsc(): void {
    if (this.closable()) this.closed.emit();
  }

  @HostListener('document:keydown', ['$event'])
  onKeydown(event: KeyboardEvent): void {
    if (event.key !== 'Tab') return;
    const dialog = this.dialogRef()?.nativeElement;
    if (!dialog) return;

    const focusables = this.getFocusableElements(dialog);
    if (focusables.length === 0) {
      event.preventDefault();
      dialog.focus();
      return;
    }

    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    const active = document.activeElement;

    if (event.shiftKey) {
      if (active === first || !dialog.contains(active)) {
        event.preventDefault();
        last.focus();
      }
    } else if (active === last || !dialog.contains(active)) {
      event.preventDefault();
      first.focus();
    }
  }

  private getFocusableElements(container: HTMLElement): HTMLElement[] {
    return Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR)).filter(
      (el) => el.offsetParent !== null || el.getClientRects().length > 0,
    );
  }
}
