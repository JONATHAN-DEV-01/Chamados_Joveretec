import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { ChamadoService } from '../../core/api/chamado.service';
import { Chamado } from '../../core/models/chamado';
import { NotificacaoService } from '../../core/notificacao/notificacao.service';
import { esquecerResultadosGuardados } from '../../shared/carregamento';
import { CamposPeriodicidade } from './campos-periodicidade';
import { criarFormularioPeriodicidade, paraConfiguracao } from './periodicidade';

/** "Converter em rotina": escolhe a periodicidade e confirma (o chamado sai da fila). */
@Component({
  selector: 'app-converter-em-rotina',
  imports: [CamposPeriodicidade],
  template: `
    @if (!aberto()) {
      <button type="button" class="btn btn-pequeno" (click)="aberto.set(true)"><span aria-hidden="true">↻</span> Converter em rotina</button>
    } @else {
      <div class="conversao">
        <h3><span aria-hidden="true" class="icone">↻</span> Converter em rotina</h3>
        <p class="dica">
          O chamado sai da fila do projeto, fica Aberto enquanto a rotina estiver vigente e passa a ter um período por
          ocorrência. Título, descrição, responsáveis e histórico continuam os mesmos.
        </p>
        <app-campos-periodicidade [formulario]="formulario" prefixo="converter" />
        <div class="acoes">
          <button type="button" class="btn btn-primario btn-pequeno" [disabled]="salvando()" (click)="converter()">
            {{ salvando() ? 'Convertendo…' : confirmando() ? 'Confirmar conversão' : 'Converter' }}
          </button>
          <button type="button" class="btn btn-fantasma btn-pequeno" (click)="cancelar()">Cancelar</button>
          @if (confirmando()) {
            <span class="dica" role="status">Clique de novo para confirmar: a conversão não pode ser desfeita.</span>
          }
        </div>
      </div>
    }
  `,
  styles: `
    .conversao { display: flex; flex-direction: column; gap: 10px; margin-top: 12px; padding: 12px; border: 1px solid var(--cor-borda); border-left: 4px solid var(--cor-rotina); border-radius: var(--raio); }
    h3 { margin: 0; }
    .icone { color: var(--cor-rotina); }
    .dica { margin: 0; }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConverterEmRotina {
  readonly chamadoId = input.required<number>();
  readonly convertido = output<Chamado>();

  private readonly chamados = inject(ChamadoService);
  private readonly notificacao = inject(NotificacaoService);
  protected readonly aberto = signal(false);
  protected readonly confirmando = signal(false);
  protected readonly salvando = signal(false);
  protected readonly formulario = criarFormularioPeriodicidade();

  protected cancelar(): void {
    this.aberto.set(false);
    this.confirmando.set(false);
  }

  protected converter(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    if (!this.confirmando()) {
      this.confirmando.set(true);
      return;
    }
    this.salvando.set(true);
    this.chamados.converterEmRotina(this.chamadoId(), paraConfiguracao(this.formulario)).subscribe({
      next: (chamado) => {
        this.salvando.set(false);
        this.cancelar();
        esquecerResultadosGuardados();
        this.notificacao.sucesso('Chamado convertido em rotina.');
        this.convertido.emit(chamado);
      },
      error: (erro: unknown) => {
        this.salvando.set(false);
        this.confirmando.set(false);
        this.notificacao.erro(erro);
      },
    });
  }
}
