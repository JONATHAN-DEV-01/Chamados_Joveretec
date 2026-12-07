import { Referencia } from './comum';
import { ConfiguracaoRotina } from './rotina';

export type Urgencia = 'BAIXA' | 'MEDIA' | 'ALTA' | 'CRITICA';
export type StatusChamado = 'ABERTO' | 'EM_ANDAMENTO' | 'CONCLUIDO';
export type OrdemChamados = 'URGENCIA' | 'POSICAO';
/** PONTUAL: chamado comum, na fila ordenável. ROTINA: recorrente, fora da fila. */
export type TipoChamado = 'PONTUAL' | 'ROTINA';
export type CampoHistorico =
  | 'CRIACAO'
  | 'TITULO'
  | 'DESCRICAO'
  | 'URGENCIA'
  | 'STATUS'
  | 'RESPONSAVEL'
  | 'RESPONSAVEL_ADICIONADO'
  | 'RESPONSAVEL_REMOVIDO'
  | 'POSICAO'
  | 'ANEXO_ADICIONADO'
  | 'ANEXO_REMOVIDO'
  | 'ROTINA_CRIADA'
  | 'ROTINA_CONVERTIDA'
  | 'ROTINA_PERIODICIDADE'
  | 'ROTINA_ANTECEDENCIA'
  | 'ROTINA_PAUSADA'
  | 'ROTINA_RETOMADA'
  | 'ROTINA_ENCERRADA'
  | 'ROTINA_ENCERRADA_AUTO'
  | 'ROTINA_REATIVADA'
  | 'OCORRENCIA_CONCLUIDA'
  | 'OCORRENCIA_REABERTA'
  | 'OCORRENCIA_PULADA';

/** Da maior para a menor, na ordem em que aparecem na interface. */
export const URGENCIAS: readonly Urgencia[] = ['CRITICA', 'ALTA', 'MEDIA', 'BAIXA'];
export const STATUS: readonly StatusChamado[] = ['ABERTO', 'EM_ANDAMENTO', 'CONCLUIDO'];
/** Concluídos saem da fila do projeto. */
export const STATUS_DA_FILA: readonly StatusChamado[] = ['ABERTO', 'EM_ANDAMENTO'];

export interface ChamadoResumo {
  id: number;
  titulo: string;
  /** Ausente nas respostas de um backend anterior às rotinas (vale PONTUAL). */
  tipo?: TipoChamado;
  /** Rótulo da periodicidade da rotina (ex.: "Semanal · seg/qua"); null nos pontuais. */
  periodicidade?: string | null;
  urgencia: Urgencia;
  status: StatusChamado;
  /** Posição na fila do projeto; null para concluídos e rotinas (fora da fila). */
  posicao: number | null;
  projeto: Referencia;
  /** Em ordem alfabética; vazio = sem responsável. */
  responsaveis: Referencia[];
  atualizadoEm: string;
  /** Inclui acompanhamentos e anexos (atualizadoEm cobre só os dados do chamado). */
  ultimaAtividadeEm: string;
}

export interface Chamado extends ChamadoResumo {
  descricao: string;
  criadoPor: Referencia;
  criadoEm: string;
  tempoGastoTotalMinutos: number;
  tempos: TemposDoChamado;
  versao: number;
}

/**
 * Tempo corrido (24h por dia), em segundos, calculado pelo histórico de status. Diferente de
 * `tempoGastoTotalMinutos`, que é o tempo informado nos acompanhamentos.
 */
export interface TemposDoChamado {
  /** Da abertura até a conclusão, ou até agora se ainda não foi concluído. */
  totalSegundos: number;
  emAndamentoSegundos: number;
}

export interface Historico {
  id: number;
  campo: CampoHistorico;
  valorAnterior: string | null;
  valorNovo: string | null;
  /** null = ação do sistema (ex.: rotina encerrada automaticamente). */
  usuario: Referencia | null;
  alteradoEm: string;
}

export interface FiltroChamados {
  projetoId?: number | null;
  responsavelId?: number | null;
  semResponsavel?: boolean;
  status?: StatusChamado[];
  urgencia?: Urgencia[];
  busca?: string;
  tipo?: TipoChamado | null;
  ordem?: OrdemChamados;
}

export interface CriarChamadoRequest {
  projetoId: number;
  titulo: string;
  descricao: string;
  urgencia: Urgencia;
  responsavelIds: number[];
  posicao: number | null;
  /** Rascunhos enviados pela descrição (colar/arrastar), ligados ao chamado na criação. */
  anexoIds: number[];
  tipo?: TipoChamado;
  /** Obrigatória quando o tipo é ROTINA. */
  rotina?: ConfiguracaoRotina | null;
}

export interface AtualizarChamadoRequest {
  titulo: string;
  descricao: string;
  urgencia: Urgencia;
  responsavelIds: number[];
  versao: number;
}
