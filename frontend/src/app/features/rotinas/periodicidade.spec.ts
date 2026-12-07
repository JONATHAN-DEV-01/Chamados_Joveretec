import { criarFormularioPeriodicidade, paraConfiguracao } from './periodicidade';

describe('formulário de periodicidade', () => {
  it('envia só os campos que valem para a periodicidade escolhida', () => {
    const f = criarFormularioPeriodicidade();
    f.patchValue({
      periodicidade: 'SEMANAL',
      diasDaSemana: ['MONDAY', 'WEDNESDAY'],
      diaDoMes: 15,
      diaUtil: true,
      dataInicio: '2026-12-07',
      diasAvisoAntecedencia: 1,
    });
    expect(paraConfiguracao(f)).toEqual({
      periodicidade: 'SEMANAL',
      intervalo: null,
      unidade: null,
      diasDaSemana: ['MONDAY', 'WEDNESDAY'],
      diaDoMes: null,
      ultimoDiaDoMes: false,
      diaUtil: false,
      dataInicio: '2026-12-07',
      dataFim: null,
      diasAvisoAntecedencia: 1,
    });
  });

  it('mensal com último dia ignora o dia do mês; personalizada leva intervalo e unidade', () => {
    const mensal = criarFormularioPeriodicidade();
    mensal.patchValue({ periodicidade: 'MENSAL', diaDoMes: 10, ultimoDiaDoMes: true, diaUtil: true });
    expect(paraConfiguracao(mensal)).toEqual(expect.objectContaining({ diaDoMes: null, ultimoDiaDoMes: true, diaUtil: true }));

    const personalizada = criarFormularioPeriodicidade();
    personalizada.patchValue({ periodicidade: 'PERSONALIZADA', intervalo: 3, unidade: 'DIAS', diasDaSemana: ['FRIDAY'] });
    expect(paraConfiguracao(personalizada)).toEqual(
      expect.objectContaining({ intervalo: 3, unidade: 'DIAS', diasDaSemana: [], diaDoMes: null }),
    );
  });

  it('valida semanal sem dia marcado e fim antes do início', () => {
    const f = criarFormularioPeriodicidade();
    f.patchValue({ periodicidade: 'SEMANAL', diasDaSemana: [], dataInicio: '2026-12-07', dataFim: '2026-12-01' });
    expect(f.hasError('semDiaDaSemana')).toBe(true);
    expect(f.hasError('fimAntesDoInicio')).toBe(true);

    f.patchValue({ diasDaSemana: ['MONDAY'], dataFim: '' });
    expect(f.valid).toBe(true);
  });

  it('antecedência fica entre 0 e 60 dias', () => {
    const f = criarFormularioPeriodicidade();
    f.patchValue({ diasDaSemana: ['MONDAY'], diasAvisoAntecedencia: 61 });
    expect(f.controls.diasAvisoAntecedencia.hasError('max')).toBe(true);
  });
});
