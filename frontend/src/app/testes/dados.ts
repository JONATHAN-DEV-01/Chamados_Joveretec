import { Chamado, ChamadoResumo } from '../core/models/chamado';
import { Pagina } from '../core/models/comum';
import { Ocorrencia, RotinaCard, StatusOcorrencia } from '../core/models/rotina';
import { LoginResponse, Usuario } from '../core/models/usuario';

/** Dados de exemplo compartilhados pelos testes. */
export const USUARIO_DEV: Usuario = {
  id: 7,
  nome: 'Ana Dev',
  email: 'ana@teste.local',
  perfil: 'DESENVOLVEDOR',
  ativo: true,
  criadoEm: '2026-10-01T10:00:00Z',
};

export const USUARIO_ADMIN: Usuario = { ...USUARIO_DEV, id: 1, nome: 'Admin', perfil: 'ADMIN' };

export function respostaLogin(usuario: Usuario = USUARIO_DEV, minutosParaExpirar = 60): LoginResponse {
  return {
    token: `token-${usuario.id}`,
    expiraEm: new Date(Date.now() + minutosParaExpirar * 60_000).toISOString(),
    usuario,
  };
}

export function chamadoResumo(id: number, posicao: number, titulo = `Chamado ${id}`): ChamadoResumo {
  return {
    id,
    titulo,
    urgencia: 'MEDIA',
    status: 'ABERTO',
    posicao,
    projeto: { id: 1, nome: 'Projeto' },
    responsaveis: [],
    atualizadoEm: '2026-10-20T12:00:00Z',
    ultimaAtividadeEm: '2026-10-20T12:00:00Z',
  };
}

export function chamado(id = 10): Chamado {
  return {
    ...chamadoResumo(id, 1, 'Erro no login'),
    descricao: 'Descrição',
    criadoPor: { id: USUARIO_DEV.id, nome: USUARIO_DEV.nome },
    criadoEm: '2026-10-20T12:00:00Z',
    tempoGastoTotalMinutos: 0,
    tempos: { totalSegundos: 0, emAndamentoSegundos: 0 },
    versao: 0,
  };
}

export function pagina<T>(itens: T[], totalItens = itens.length, tamanho = 20, numero = 0): Pagina<T> {
  return { itens, pagina: numero, tamanho, totalItens, totalPaginas: Math.ceil(totalItens / tamanho) };
}

export function ocorrencia(id: number, prazo: string, status: StatusOcorrencia = 'PENDENTE', extra: Partial<Ocorrencia> = {}): Ocorrencia {
  return {
    id,
    periodoInicio: prazo,
    prazo,
    status,
    dataExecucao: null,
    concluidaEm: null,
    concluidaPor: null,
    observacao: null,
    linkEvidencia: null,
    justificativa: null,
    ...extra,
  };
}

export function rotinaCard(id: number, extra: Partial<RotinaCard> = {}): RotinaCard {
  return {
    id,
    titulo: `Rotina ${id}`,
    urgencia: 'MEDIA',
    responsaveis: [],
    periodicidade: 'SEMANAL',
    rotulo: 'Semanal · seg',
    ativa: true,
    situacao: 'PROXIMA',
    ocorrenciaAtual: ocorrencia(100 + id, '2026-12-10'),
    diasParaPrazo: 3,
    naoRealizadas: 0,
    ultimaConclusao: null,
    progresso: 50,
    trilha: [],
    aderencia: null,
    proximoPrazo: '2026-12-10',
    dataFim: null,
    ...extra,
  };
}
