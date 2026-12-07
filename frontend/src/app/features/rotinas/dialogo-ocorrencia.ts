import { ChangeDetectionStrategy, Component, ElementRef, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RotinaService } from '../../core/api/rotina.service';
import { Ocorrencia, RotinaCard } from '../../core/models/rotina';
import { NotificacaoService } from '../../core/notificacao/notificacao.service';
import { ErroCampo } from '../../shared/formularios/erro-campo';
import { aplicarErrosDoServidor } from '../../shared/formularios/erros-servidor';
import { dataCompleta, hojeIso } from './textos';

export type ModoDialogo = 'concluir' | 'pular';

/** O que abrir: qual período, de qual rotina e para quê. */
export interface PedidoDeOcorrencia {
  modo: ModoDialogo;
  titulo: string;
  ocorrencia: Ocorrencia;
}

/** Resultado de uma ação: o card atualizado e o período afetado (para o "Desfazer"). */
export interface OcorrenciaResolvida {
  modo: ModoDialogo;
  card: RotinaCard;
  ocorrenciaId: number;
}

/** "Marcar como feita" (data, observação, link) ou "Pular este período" (justificativa obrigatória). */
@Component({
  selector: 'app-dialogo-ocorrencia',
  imports: [ReactiveFormsModule, ErroCampo],
  template: `
    <dialog
      #dialogo
      class="dialogo"
      aria-labelledby="titulo-ocorrencia"
      (cancel)="$event.preventDefault(); fechar()"
      (click)="cliqueFora($event)"
    >
      @if (pedido(); as p) {
        <form class="caixa" [formGroup]="formulario" (ngSubmit)="confirmar()" novalidate>
          <header>
            <p class="rotulo">↻ {{ p.titulo }}</p>
            <h2 id="titulo-ocorrencia">{{ p.modo === 'concluir' ? 'Marcar como feita' : 'Pular este período' }}</h2>
            <p class="texto-suave periodo">
              Período de {{ dataCompleta(p.ocorrencia.periodoInicio) }} a {{ dataCompleta(p.ocorrencia.prazo) }}
            </p>
          </header>

          @if (p.modo === 'concluir') {
            <div class="campo">
              <label for="ocorrencia-data">Feita em</label>
              <input id="ocorrencia-data" type="date" formControlName="dataExecucao" [max]="hoje" />
              <app-erro-campo [controle]="formulario.controls.dataExecucao" />
              @if (formulario.controls.dataExecucao.value > p.ocorrencia.prazo) {
                <span class="dica">Depois do prazo: conta como feita com atraso.</span>
              }
            </div>
            <div class="campo">
              <label for="ocorrencia-observacao">Observação (opcional)</label>
              <textarea id="ocorrencia-observacao" formControlName="observacao" rows="3" maxlength="2000"></textarea>
            </div>
            <div class="campo">
              <label for="ocorrencia-link">Link de evidência (opcional)</label>
              <input id="ocorrencia-link" type="url" formControlName="linkEvidencia" placeholder="https://…" maxlength="1000" />
              <app-erro-campo [controle]="formulario.controls.linkEvidencia" mensagemFormato="Use um endereço que comece com http:// ou https://." />
            </div>
          } @else {
            <div class="campo">
              <label for="ocorrencia-justificativa">Justificativa</label>
              <textarea id="ocorrencia-justificativa" formControlName="justificativa" rows="3" maxlength="2000"
                placeholder="Ex.: feriado, sistema fora do ar, não se aplica neste mês"></textarea>
              <app-erro-campo [controle]="formulario.controls.justificativa" />
              <span class="dica">O período pulado não conta na % de aderência.</span>
            </div>
          }

          <footer>
            <button type="button" class="btn btn-fantasma" (click)="fechar()">Cancelar</button>
            <button type="submit" class="btn btn-primario" [disabled]="salvando()">
              {{ salvando() ? 'Salvando…' : p.modo === 'concluir' ? 'Marcar como feita' : 'Pular período' }}
            </button>
          </footer>
        </form>
      }
    </dialog>
  `,
  styles: `
    .dialogo { width: min(480px, calc(100vw - 32px)); padding: 0; border: 1px solid var(--cor-borda); border-radius: var(--raio); background: var(--cor-painel); color: var(--cor-texto); box-shadow: 0 20px 60px rgb(0 0 0 / 0.45); }
    .dialogo::backdrop { background: rgb(0 0 0 / 0.6); }
    .caixa { display: flex; flex-direction: column; gap: 14px; padding: 18px 20px; }
    header h2 { margin: 2px 0 0; }
    header .rotulo { margin: 0; color: var(--cor-rotina); }
    .periodo { margin: 4px 0 0; font-size: 0.85rem; }
    .campo textarea { min-height: 80px; }
    footer { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 8px; }
    @media (max-width: 480px) { footer .btn { flex: 1 1 auto; } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DialogoOcorrencia {
  /** null = fechado. */
  readonly pedido = input<PedidoDeOcorrencia | null>(null);
  readonly fechado = output<void>();
  readonly resolvido = output<OcorrenciaResolvida>();

  private readonly rotinas = inject(RotinaService);
  private readonly notificacao = inject(NotificacaoService);
  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dialogo');
  protected readonly dataCompleta = dataCompleta;
  protected readonly hoje = hojeIso();
  protected readonly salvando = signal(false);

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    dataExecucao: [hojeIso(), Validators.required],
    observacao: ['', Validators.maxLength(2000)],
    linkEvidencia: ['', [Validators.maxLength(1000), Validators.pattern(/^https?:\/\/\S+$/i)]],
    justificativa: ['', [Validators.maxLength(2000)]],
  });

  constructor() {
    effect(() => {
      const dialogo = this.dialogo().nativeElement;
      const pedido = this.pedido();
      if (pedido && !dialogo.open) {
        this.preparar(pedido);
        dialogo.showModal();
      } else if (!pedido && dialogo.open) {
        dialogo.close();
      }
    });
  }

  protected cliqueFora(evento: MouseEvent): void {
    if (evento.target === this.dialogo().nativeElement) {
      this.fechar();
    }
  }

  protected fechar(): void {
    if (!this.salvando()) {
      this.fechado.emit();
    }
  }

  protected confirmar(): void {
    const pedido = this.pedido();
    if (!pedido || this.salvando()) {
      return;
    }
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const v = this.formulario.getRawValue();
    const id = pedido.ocorrencia.id;
    const acao =
      pedido.modo === 'concluir'
        ? this.rotinas.concluir(id, {
            dataExecucao: v.dataExecucao,
            observacao: v.observacao.trim() || null,
            linkEvidencia: v.linkEvidencia.trim() || null,
          })
        : this.rotinas.pular(id, v.justificativa.trim());
    this.salvando.set(true);
    acao.subscribe({
      next: (card) => {
        this.salvando.set(false);
        this.resolvido.emit({ modo: pedido.modo, card, ocorrenciaId: id });
      },
      error: (erro: unknown) => {
        this.salvando.set(false);
        if (!aplicarErrosDoServidor(this.formulario, erro)) {
          this.notificacao.erro(erro);
        }
      },
    });
  }

  private preparar(pedido: PedidoDeOcorrencia): void {
    // Prazo já passou: a data sugerida é hoje (feita com atraso); senão, também hoje.
    this.formulario.reset({ dataExecucao: hojeIso(), observacao: '', linkEvidencia: '', justificativa: '' });
    const justificativa = this.formulario.controls.justificativa;
    justificativa.setValidators(
      pedido.modo === 'pular' ? [Validators.required, Validators.maxLength(2000)] : [Validators.maxLength(2000)],
    );
    justificativa.updateValueAndValidity();
  }
}
