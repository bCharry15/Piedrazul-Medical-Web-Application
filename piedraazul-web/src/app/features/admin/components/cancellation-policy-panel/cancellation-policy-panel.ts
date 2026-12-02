import {
  Component,
  OnInit,
  inject,
  signal,
} from '@angular/core';

import { FormsModule } from '@angular/forms';

import {
  CancellationPolicyService,
} from '../../../../core/services/cancellation-policy';

import {
  LanguageService,
} from '../../../../core/i18n/language';

@Component({
  selector: 'app-cancellation-policy-panel',
  imports: [FormsModule],
  templateUrl: './cancellation-policy-panel.html',
  styleUrl: './cancellation-policy-panel.scss',
})
export class CancellationPolicyPanel implements OnInit {
  private readonly service =
    inject(CancellationPolicyService);

  readonly i18n = inject(LanguageService);

  readonly hours = signal<number | null>(null);
  readonly savedHours = signal<number | null>(null);

  readonly loading = signal(false);
  readonly saving = signal(false);

  readonly error = signal('');
  readonly success = signal('');

  ngOnInit(): void {
    this.load();
  }

  text(es: string, en: string): string {
    return this.i18n.language() === 'es' ? es : en;
  }

  get valid(): boolean {
    const value = this.hours();

    return value !== null
      && Number.isInteger(value)
      && value >= 0
      && value <= 2147483647;
  }

  load(): void {
    if (this.loading() || this.saving()) {
      return;
    }

    this.loading.set(true);
    this.error.set('');
    this.success.set('');

    this.service.get().subscribe({
      next: (policy) => {
        this.hours.set(policy.minimumHours);
        this.savedHours.set(policy.minimumHours);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);

        this.error.set(
          this.text(
            'No fue posible consultar la política. Intenta actualizar.',
            'Could not load the policy. Try refreshing.'
          )
        );
      },
    });
  }

  save(): void {
    if (
      !this.valid
      || this.savedHours() === null
      || this.loading()
      || this.saving()
    ) {
      return;
    }

    this.saving.set(true);
    this.error.set('');
    this.success.set('');

    this.service.update(this.hours()!).subscribe({
      next: (policy) => {
        this.hours.set(policy.minimumHours);
        this.savedHours.set(policy.minimumHours);
        this.saving.set(false);

        this.success.set(
          this.text(
            'Política guardada. El nuevo plazo ya está vigente.',
            'Policy saved. The new notice period is now effective.'
          )
        );
      },
      error: () => {
        this.saving.set(false);

        this.error.set(
          this.text(
            'No fue posible guardar la política. Comprueba tu acceso como administrador.',
            'Could not save the policy. Check your administrator access.'
          )
        );
      },
    });
  }
}