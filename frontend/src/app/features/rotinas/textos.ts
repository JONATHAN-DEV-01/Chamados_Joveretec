import { RotinaCard, SituacaoRotina, StatusOcorrencia } from '../../core/models/rotina';
import { ROTULO_STATUS_OCORRENCIA } from '../../shared/rotulos';

/** AAAA-MM-DD → dd/mm (montado à mão: a data não tem fuso e não pode "voltar um dia"). */
export function diaMes(data: string | null | undefined): string {
  if (!data) {
    return '—';
  }
  const [, mes, dia] = data.split('-');
  return `${dia}/${mes}`;
}

/** AAAA-MM-DD → dd/mm/aaaa. */
export function dataCompleta(data: string | null | undefined): string {
  if (!data) {
    return '—';
  }
  const [ano, mes, dia] = data.split('-');
  return `${dia}/${mes}/${ano}`;
}

/** Hoje no fuso do navegador, como AAAA-MM-DD (valor padrão de campos de data). */
export function hojeIso(agora = new Date()): string {
  const mes = String(agora.getMonth() + 1).padStart(2, '0');
  const dia = String(agora.getDate()).padStart(2, '0');
  return `${agora.getFullYear()}-${mes}-${dia}`;
}

function plural(n: number, singular: string, varios: string): string {
  return `${n} ${n === 1 ? singular : varios}`;
}

export function textoNaoRealizadas(n: number): string {
  return n === 1 ? '1 período não realizado' : `${n} períodos não realizados`;
}

/** Ícone de cada situação: a cor nunca aparece sozinha. */
export const ICONE_SITUACAO: Record<SituacaoRotina, string> = {
  ATRASADA: '⚠',
  NAO_REALIZADA: '✕',
  VENCE_HOJE: '⏰',
  PROXIMA: '⏳',
  EM_DIA: '✓',
  PAUSADA: '⏸',
};

/**
 * Situação em texto para o card: "Vence em 3 dias", "Vence hoje", "Atrasada há 2 dias",
 * "Feita em 05/12 por Kauã", "2 períodos não realizados", "Pausada".
 */
export function textoSituacao(card: RotinaCard): string {
  const dias = card.diasParaPrazo;
  switch (card.situacao) {
    case 'PAUSADA':
      return 'Pausada';
    case 'ATRASADA':
      return `Atrasada há ${plural(-(dias ?? 0), 'dia', 'dias')}`;
    case 'NAO_REALIZADA':
      return textoNaoRealizadas(card.naoRealizadas);
    case 'VENCE_HOJE':
      return 'Vence hoje';
    case 'PROXIMA':
    case 'EM_DIA':
      if (dias !== null && card.ocorrenciaAtual) {
        return dias === 1 ? 'Vence amanhã' : `Vence em ${dias} dias`;
      }
      if (card.ultimaConclusao?.dataExecucao) {
        const quem = card.ultimaConclusao.concluidaPor?.nome;
        return `Feita em ${diaMes(card.ultimaConclusao.dataExecucao)}${quem ? ` por ${quem}` : ''}`;
      }
      return card.proximoPrazo ? `Próximo prazo em ${diaMes(card.proximoPrazo)}` : 'Sem períodos previstos';
  }
}

/** Linhas extras do card (pendências anteriores e fim da vigência). */
export function avisosDoCard(card: RotinaCard): string[] {
  const avisos: string[] = [];
  if (card.naoRealizadas > 0 && card.situacao !== 'NAO_REALIZADA') {
    avisos.push(`Também há ${textoNaoRealizadas(card.naoRealizadas)}`);
  }
  if (card.situacao === 'EM_DIA' && card.ocorrenciaAtual === null && card.proximoPrazo && card.ultimaConclusao) {
    avisos.push(`Próximo prazo em ${diaMes(card.proximoPrazo)}`);
  }
  if (card.dataFim) {
    avisos.push(`Encerra em ${diaMes(card.dataFim)}`);
  }
  return avisos;
}

/** Símbolo de cada bolinha da trilha (forma e cor juntas). */
export const SIMBOLO_TRILHA: Record<StatusOcorrencia, string> = {
  CONCLUIDA: '✓',
  CONCLUIDA_COM_ATRASO: '!',
  NAO_REALIZADA: '✕',
  PENDENTE: '✕',
  NAO_APLICAVEL: '–',
};

export function descricaoTrilha(status: StatusOcorrencia): string {
  return status === 'PENDENTE' ? 'Vencida, ainda pendente' : ROTULO_STATUS_OCORRENCIA[status];
}

/** Grupos da aba, na ordem pedida (Pausadas fica recolhido). */
export interface GrupoDeRotinas {
  chave: string;
  titulo: string;
  situacoes: SituacaoRotina[];
  recolhido?: boolean;
}

export const GRUPOS: readonly GrupoDeRotinas[] = [
  { chave: 'atrasadas', titulo: 'Atrasadas', situacoes: ['ATRASADA', 'NAO_REALIZADA'] },
  { chave: 'hoje', titulo: 'Vencem hoje', situacoes: ['VENCE_HOJE'] },
  { chave: 'proximas', titulo: 'Próximas', situacoes: ['PROXIMA'] },
  { chave: 'em-dia', titulo: 'Em dia / concluídas no período', situacoes: ['EM_DIA'] },
  { chave: 'pausadas', titulo: 'Pausadas', situacoes: ['PAUSADA'], recolhido: true },
];
