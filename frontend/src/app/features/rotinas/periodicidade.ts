import { AbstractControl, FormControl, FormGroup, ValidationErrors, Validators } from '@angular/forms';
import { ConfiguracaoRotina, DiaDaSemana, Periodicidade, UnidadeIntervalo } from '../../core/models/rotina';
import { hojeIso } from './textos';

export type FormularioPeriodicidade = FormGroup<{
  periodicidade: FormControl<Periodicidade>;
  intervalo: FormControl<number>;
  unidade: FormControl<UnidadeIntervalo>;
  diasDaSemana: FormControl<DiaDaSemana[]>;
  diaDoMes: FormControl<number | null>;
  ultimoDiaDoMes: FormControl<boolean>;
  diaUtil: FormControl<boolean>;
  dataInicio: FormControl<string>;
  dataFim: FormControl<string>;
  diasAvisoAntecedencia: FormControl<number>;
}>;

const POR_SEMANA: readonly Periodicidade[] = ['SEMANAL', 'QUINZENAL'];
const POR_MES: readonly Periodicidade[] = ['MENSAL', 'BIMESTRAL', 'TRIMESTRAL', 'SEMESTRAL', 'ANUAL'];

/** A periodicidade usa dias da semana? (semanal, quinzenal ou personalizada em semanas) */
export function usaDiasDaSemana(periodicidade: Periodicidade, unidade: UnidadeIntervalo): boolean {
  return POR_SEMANA.includes(periodicidade) || (periodicidade === 'PERSONALIZADA' && unidade === 'SEMANAS');
}

/** A periodicidade usa dia do mês? (mensal a anual ou personalizada em meses) */
export function usaDiaDoMes(periodicidade: Periodicidade, unidade: UnidadeIntervalo): boolean {
  return POR_MES.includes(periodicidade) || (periodicidade === 'PERSONALIZADA' && unidade === 'MESES');
}

/** Mesmas regras do backend, para avisar antes de enviar. */
export function validarPeriodicidade(controle: AbstractControl): ValidationErrors | null {
  const v = (controle as FormularioPeriodicidade).getRawValue();
  const erros: ValidationErrors = {};
  if (v.periodicidade === 'SEMANAL' && v.diasDaSemana.length === 0) {
    erros['semDiaDaSemana'] = true;
  }
  if (v.dataFim && v.dataInicio && v.dataFim < v.dataInicio) {
    erros['fimAntesDoInicio'] = true;
  }
  return Object.keys(erros).length ? erros : null;
}

export function criarFormularioPeriodicidade(inicial?: ConfiguracaoRotina | null): FormularioPeriodicidade {
  const c = inicial;
  return new FormGroup(
    {
      periodicidade: new FormControl<Periodicidade>(c?.periodicidade ?? 'SEMANAL', {
        nonNullable: true,
        validators: Validators.required,
      }),
      intervalo: new FormControl(c?.intervalo ?? 2, {
        nonNullable: true,
        validators: [Validators.required, Validators.min(1), Validators.max(365)],
      }),
      unidade: new FormControl<UnidadeIntervalo>(c?.unidade ?? 'DIAS', { nonNullable: true }),
      diasDaSemana: new FormControl<DiaDaSemana[]>(c?.diasDaSemana ?? [], { nonNullable: true }),
      diaDoMes: new FormControl<number | null>(c?.diaDoMes ?? null, [Validators.min(1), Validators.max(31)]),
      ultimoDiaDoMes: new FormControl(c?.ultimoDiaDoMes ?? false, { nonNullable: true }),
      diaUtil: new FormControl(c?.diaUtil ?? false, { nonNullable: true }),
      dataInicio: new FormControl(c?.dataInicio ?? hojeIso(), { nonNullable: true, validators: Validators.required }),
      dataFim: new FormControl(c?.dataFim ?? '', { nonNullable: true }),
      diasAvisoAntecedencia: new FormControl(c?.diasAvisoAntecedencia ?? 2, {
        nonNullable: true,
        validators: [Validators.required, Validators.min(0), Validators.max(60)],
      }),
    },
    { validators: validarPeriodicidade },
  );
}

/** Valor do formulário no formato da API (só os campos que valem para a periodicidade escolhida). */
export function paraConfiguracao(formulario: FormularioPeriodicidade): ConfiguracaoRotina {
  const v = formulario.getRawValue();
  const personalizada = v.periodicidade === 'PERSONALIZADA';
  const porSemana = usaDiasDaSemana(v.periodicidade, v.unidade);
  const porMes = usaDiaDoMes(v.periodicidade, v.unidade);
  return {
    periodicidade: v.periodicidade,
    intervalo: personalizada ? Number(v.intervalo) : null,
    unidade: personalizada ? v.unidade : null,
    diasDaSemana: porSemana ? v.diasDaSemana : [],
    diaDoMes: porMes && !v.ultimoDiaDoMes && v.diaDoMes ? Number(v.diaDoMes) : null,
    ultimoDiaDoMes: porMes && v.ultimoDiaDoMes,
    diaUtil: porMes && v.diaUtil,
    dataInicio: v.dataInicio,
    dataFim: v.dataFim || null,
    diasAvisoAntecedencia: Number(v.diasAvisoAntecedencia),
  };
}
