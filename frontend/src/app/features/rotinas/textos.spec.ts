import { ocorrencia, rotinaCard } from '../../testes/dados';
import { avisosDoCard, dataCompleta, diaMes, textoSituacao } from './textos';

describe('textos das rotinas', () => {
  it('formata datas sem passar por fuso', () => {
    expect(diaMes('2026-12-05')).toBe('05/12');
    expect(dataCompleta('2026-01-31')).toBe('31/01/2026');
    expect(diaMes(null)).toBe('—');
  });

  it('descreve cada situação em texto', () => {
    expect(textoSituacao(rotinaCard(1, { situacao: 'PROXIMA', diasParaPrazo: 3 }))).toBe('Vence em 3 dias');
    expect(textoSituacao(rotinaCard(1, { situacao: 'PROXIMA', diasParaPrazo: 1 }))).toBe('Vence amanhã');
    expect(textoSituacao(rotinaCard(1, { situacao: 'VENCE_HOJE', diasParaPrazo: 0 }))).toBe('Vence hoje');
    expect(textoSituacao(rotinaCard(1, { situacao: 'ATRASADA', diasParaPrazo: -2 }))).toBe('Atrasada há 2 dias');
    expect(textoSituacao(rotinaCard(1, { situacao: 'ATRASADA', diasParaPrazo: -1 }))).toBe('Atrasada há 1 dia');
    expect(textoSituacao(rotinaCard(1, { situacao: 'NAO_REALIZADA', naoRealizadas: 1 }))).toBe('1 período não realizado');
    expect(textoSituacao(rotinaCard(1, { situacao: 'NAO_REALIZADA', naoRealizadas: 3 }))).toBe('3 períodos não realizados');
    expect(textoSituacao(rotinaCard(1, { situacao: 'PAUSADA' }))).toBe('Pausada');
  });

  it('em dia sem período aberto mostra a última conclusão', () => {
    const feita = ocorrencia(9, '2026-12-05', 'CONCLUIDA', { dataExecucao: '2026-12-05', concluidaPor: { id: 3, nome: 'Kauã' } });
    const card = rotinaCard(1, { situacao: 'EM_DIA', ocorrenciaAtual: null, diasParaPrazo: null, ultimaConclusao: feita, proximoPrazo: '2026-12-12' });
    expect(textoSituacao(card)).toBe('Feita em 05/12 por Kauã');
    expect(avisosDoCard(card)).toEqual(['Próximo prazo em 12/12']);
  });

  it('avisa data de fim e pendências antigas além da situação principal', () => {
    const card = rotinaCard(1, { situacao: 'VENCE_HOJE', naoRealizadas: 2, dataFim: '2026-12-31' });
    expect(avisosDoCard(card)).toEqual(['Também há 2 períodos não realizados', 'Encerra em 31/12']);
  });
});
