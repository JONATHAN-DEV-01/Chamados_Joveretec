import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * Marca de rotina: ícone ↻ + texto, sempre juntos (a cor de rotina sozinha não basta, porque a
 * paleta pessoal pode ter um tom parecido).
 */
@Component({
  selector: 'app-badge-rotina',
  template: `<span class="badge" [attr.title]="'Rotina: ' + (rotulo() || 'recorrente')"
    ><span aria-hidden="true" class="icone">↻</span><span class="sr-only">Rotina: </span>{{ rotulo() || 'Rotina' }}</span
  >`,
  styles: `
    :host { display: inline-flex; }
    .badge {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 2px 10px;
      border: 1px solid var(--cor-rotina);
      border-radius: 999px;
      background: var(--cor-rotina-suave);
      color: var(--cor-texto);
      font-size: 0.78rem;
      font-weight: 600;
      white-space: nowrap;
    }
    .icone { color: var(--cor-rotina); font-size: 0.95rem; line-height: 1; }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BadgeRotina {
  /** Rótulo da periodicidade (ex.: "Semanal · seg/qua"); sem ele, só "Rotina". */
  readonly rotulo = input<string | null | undefined>();
}
