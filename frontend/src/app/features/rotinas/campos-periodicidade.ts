import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { ReactiveFormsModule } from '@angular/forms';
import { catchError, debounceTime, map, of, startWith, switchMap } from 'rxjs';
import { ApiErro } from '../../core/api/api-erro';
import { RotinaService } from '../../core/api/rotina.service';
import { DIAS_DA_SEMANA, DiaDaSemana, PERIODICIDADES, Previsao } from '../../core/models/rotina';
import { ErroCampo } from '../../shared/formularios/erro-campo';
import { DIA_ABREVIADO, ROTULO_PERIODICIDADE } from '../../shared/rotulos';
import { FormularioPeriodicidade, paraConfiguracao, usaDiaDoMes, usaDiasDaSemana } from './periodicidade';
import { dataCompleta } from './textos';

const ATRASO_PREVIA_MS = 300;

/**
 * Campos da periodicidade da rotina com pré-visualização em linguagem natural e as próximas 3
 * datas (calculadas pelo backend, que é quem gera os períodos). Usado na criação, na conversão e
 * na edição.
 */
@Component({
  selector: 'app-campos-periodicidade',
  imports: [ReactiveFormsModule, ErroCampo],
  templateUrl: './campos-periodicidade.html',
  styleUrl: './campos-periodicidade.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CamposPeriodicidade {
  readonly formulario = input.required<FormularioPeriodicidade>();
  /** Prefixo dos ids, para dois formulários não colidirem na mesma página. */
  readonly prefixo = input('rotina');

  private readonly rotinas = inject(RotinaService);
  protected readonly PERIODICIDADES = PERIODICIDADES;
  protected readonly DIAS = DIAS_DA_SEMANA;
  protected readonly ROTULO_PERIODICIDADE = ROTULO_PERIODICIDADE;
  protected readonly DIA_ABREVIADO = DIA_ABREVIADO;
  protected readonly dataCompleta = dataCompleta;

  /** Valor do formulário como signal (o formulário não é reativo a signals). */
  private readonly valor = toSignal(
    toObservable(this.formulario).pipe(
      switchMap((f) => f.valueChanges.pipe(startWith(f.value), map(() => f.getRawValue()))),
    ),
  );
  protected readonly porSemana = computed(() => {
    const v = this.valor();
    return !!v && usaDiasDaSemana(v.periodicidade, v.unidade);
  });
  protected readonly porMes = computed(() => {
    const v = this.valor();
    return !!v && usaDiaDoMes(v.periodicidade, v.unidade);
  });
  protected readonly personalizada = computed(() => this.valor()?.periodicidade === 'PERSONALIZADA');
  protected readonly diasMarcados = computed(() => this.valor()?.diasDaSemana ?? []);
  protected readonly ultimoDia = computed(() => this.valor()?.ultimoDiaDoMes ?? false);

  protected readonly previa = toSignal(
    toObservable(this.formulario).pipe(
      switchMap((f) =>
        f.valueChanges.pipe(
          startWith(f.value),
          debounceTime(ATRASO_PREVIA_MS),
          switchMap(() =>
            f.controls.dataInicio.value
              ? this.rotinas.prever(paraConfiguracao(f)).pipe(
                  catchError((erro: unknown) =>
                    of<Previsao>({ valida: false, erros: [ApiErro.mensagemDe(erro)], rotulo: null, frase: null, proximas: [] }),
                  ),
                )
              : of<Previsao>({ valida: false, erros: ['Informe a data de início.'], rotulo: null, frase: null, proximas: [] }),
          ),
        ),
      ),
    ),
  );

  protected alternarDia(dia: DiaDaSemana): void {
    const controle = this.formulario().controls.diasDaSemana;
    const atuais = controle.value;
    const novos = atuais.includes(dia) ? atuais.filter((d) => d !== dia) : [...atuais, dia];
    controle.setValue(DIAS_DA_SEMANA.filter((d) => novos.includes(d)));
    controle.markAsDirty();
    this.formulario().markAsDirty();
  }
}
