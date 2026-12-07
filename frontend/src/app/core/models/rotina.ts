import { Referencia } from './comum';
import { Urgencia } from './chamado';

export type Periodicidade =
  | 'DIARIA'
  | 'SEMANAL'
  | 'QUINZENAL'
  | 'MENSAL'
  | 'BIMESTRAL'
  | 'TRIMESTRAL'
  | 'SEMESTRAL'
  | 'ANUAL'
  | 'PERSONALIZADA';
export type UnidadeIntervalo = 'DIAS' | 'SEMANAS' | 'MESES';
/** Como no Java (java.time.DayOfWeek). */
export type DiaDaSemana = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';
export type StatusOcorrencia = 'PENDENTE' | 'CONCLUIDA' | 'CONCLUIDA_COM_ATRASO' | 'NAO_APLICAVEL' | 'NAO_REALIZADA';
/** Na ordem dos grupos da aba (mais urgente primeiro). */
export type SituacaoRotina = 'ATRASADA' | 'NAO_REALIZADA' | 'VENCE_HOJE' | 'PROXIMA' | 'EM_DIA' | 'PAUSADA';

export const PERIODICIDADES: readonly Periodicidade[] = [
  'DIARIA',
  'SEMANAL',
  'QUINZENAL',
  'MENSAL',
  'BIMESTRAL',
  'TRIMESTRAL',
  'SEMESTRAL',
  'ANUAL',
  'PERSONALIZADA',
];
export const DIAS_DA_SEMANA: readonly DiaDaSemana[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];
export const SITUACOES: readonly SituacaoRotina[] = ['ATRASADA', 'NAO_REALIZADA', 'VENCE_HOJE', 'PROXIMA', 'EM_DIA', 'PAUSADA'];

/** Datas no formato AAAA-MM-DD (sem hora nem fuso). */
export interface ConfiguracaoRotina {
  periodicidade: Periodicidade;
  intervalo?: number | null;
  unidade?: UnidadeIntervalo | null;
  diasDaSemana?: DiaDaSemana[];
  diaDoMes?: number | null;
  ultimoDiaDoMes?: boolean;
  diaUtil?: boolean;
  dataInicio: string;
  dataFim?: string | null;
  diasAvisoAntecedencia?: number;
}

export interface Ocorrencia {
  id: number;
  periodoInicio: string;
  prazo: string;
  status: StatusOcorrencia;
  dataExecucao: string | null;
  concluidaEm: string | null;
  concluidaPor: Referencia | null;
  observacao: string | null;
  linkEvidencia: string | null;
  justificativa: string | null;
}

/** Card da aba Rotinas. `diasParaPrazo` negativo = atrasada há N dias. */
export interface RotinaCard {
  id: number;
  titulo: string;
  urgencia: Urgencia;
  responsaveis: Referencia[];
  periodicidade: Periodicidade;
  rotulo: string;
  ativa: boolean;
  situacao: SituacaoRotina;
  /** Período do botão "Marcar como feita" (o vencido pendente ou o atual). */
  ocorrenciaAtual: Ocorrencia | null;
  diasParaPrazo: number | null;
  naoRealizadas: number;
  ultimaConclusao: Ocorrencia | null;
  /** 0–100: quanto do período atual já passou. */
  progresso: number;
  /** Do período mais antigo para o mais recente (no máximo 8). */
  trilha: StatusOcorrencia[];
  aderencia: number | null;
  proximoPrazo: string | null;
  dataFim: string | null;
}

/** `total` e `comPendencia` ignoram os filtros (contadores da aba). */
export interface RotinasDoProjeto {
  itens: RotinaCard[];
  total: number;
  comPendencia: number;
}

export interface RotinaDetalhe {
  cartao: RotinaCard;
  projeto: Referencia;
  configuracao: ConfiguracaoRotina;
  frase: string;
  pausadaEm: string | null;
  encerrada: boolean;
  proximas: string[];
  versao: number;
}

export interface Previsao {
  valida: boolean;
  erros: string[];
  rotulo: string | null;
  frase: string | null;
  proximas: string[];
}

export interface FiltroRotinas {
  projetoId: number;
  busca?: string;
  responsavelId?: number | null;
  semResponsavel?: boolean;
  periodicidade?: Periodicidade[];
  situacao?: SituacaoRotina[];
}

export interface ConcluirOcorrenciaRequest {
  dataExecucao?: string | null;
  observacao?: string | null;
  linkEvidencia?: string | null;
}
