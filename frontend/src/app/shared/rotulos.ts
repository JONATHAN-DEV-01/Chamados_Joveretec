import { Pipe, PipeTransform } from '@angular/core';
import { CampoHistorico, StatusChamado, TipoChamado, Urgencia } from '../core/models/chamado';
import { DiaDaSemana, Periodicidade, SituacaoRotina, StatusOcorrencia } from '../core/models/rotina';
import { Perfil } from '../core/models/usuario';

export const ROTULO_URGENCIA: Record<Urgencia, string> = {
  BAIXA: 'Baixa',
  MEDIA: 'Média',
  ALTA: 'Alta',
  CRITICA: 'Crítica',
};

export const ROTULO_STATUS: Record<StatusChamado, string> = {
  ABERTO: 'Aberto',
  EM_ANDAMENTO: 'Em andamento',
  CONCLUIDO: 'Concluído',
};

export const ROTULO_PERFIL: Record<Perfil, string> = {
  ADMIN: 'Administrador',
  DESENVOLVEDOR: 'Desenvolvedor',
};

export const ROTULO_CAMPO_HISTORICO: Record<CampoHistorico, string> = {
  CRIACAO: 'Criação',
  TITULO: 'Título',
  DESCRICAO: 'Descrição',
  URGENCIA: 'Urgência',
  STATUS: 'Status',
  RESPONSAVEL: 'Responsável',
  RESPONSAVEL_ADICIONADO: 'Responsável adicionado',
  RESPONSAVEL_REMOVIDO: 'Responsável removido',
  POSICAO: 'Posição na fila',
  ANEXO_ADICIONADO: 'Anexo adicionado',
  ANEXO_REMOVIDO: 'Anexo removido',
  ROTINA_CRIADA: 'Rotina criada',
  ROTINA_CONVERTIDA: 'Convertido em rotina',
  ROTINA_PERIODICIDADE: 'Periodicidade',
  ROTINA_ANTECEDENCIA: 'Antecedência do aviso',
  ROTINA_PAUSADA: 'Rotina pausada',
  ROTINA_RETOMADA: 'Rotina retomada',
  ROTINA_ENCERRADA: 'Rotina encerrada',
  ROTINA_ENCERRADA_AUTO: 'Rotina encerrada automaticamente',
  ROTINA_REATIVADA: 'Rotina reativada',
  OCORRENCIA_CONCLUIDA: 'Período concluído',
  OCORRENCIA_REABERTA: 'Período reaberto',
  OCORRENCIA_PULADA: 'Período pulado',
};

export const ROTULO_TIPO: Record<TipoChamado, string> = {
  PONTUAL: 'Chamado pontual',
  ROTINA: 'Rotina',
};

export const ROTULO_PERIODICIDADE: Record<Periodicidade, string> = {
  DIARIA: 'Diária',
  SEMANAL: 'Semanal',
  QUINZENAL: 'Quinzenal',
  MENSAL: 'Mensal',
  BIMESTRAL: 'Bimestral',
  TRIMESTRAL: 'Trimestral',
  SEMESTRAL: 'Semestral',
  ANUAL: 'Anual',
  PERSONALIZADA: 'Personalizada',
};

export const ROTULO_SITUACAO: Record<SituacaoRotina, string> = {
  ATRASADA: 'Atrasada',
  NAO_REALIZADA: 'Não realizada',
  VENCE_HOJE: 'Vence hoje',
  PROXIMA: 'Próxima',
  EM_DIA: 'Em dia',
  PAUSADA: 'Pausada',
};

export const ROTULO_STATUS_OCORRENCIA: Record<StatusOcorrencia, string> = {
  PENDENTE: 'Pendente',
  CONCLUIDA: 'Feita no prazo',
  CONCLUIDA_COM_ATRASO: 'Feita com atraso',
  NAO_APLICAVEL: 'Pulada',
  NAO_REALIZADA: 'Não realizada',
};

export const DIA_ABREVIADO: Record<DiaDaSemana, string> = {
  MONDAY: 'seg',
  TUESDAY: 'ter',
  WEDNESDAY: 'qua',
  THURSDAY: 'qui',
  FRIDAY: 'sex',
  SATURDAY: 'sáb',
  SUNDAY: 'dom',
};

@Pipe({ name: 'rotuloUrgencia' })
export class RotuloUrgenciaPipe implements PipeTransform {
  transform(valor: Urgencia): string {
    return ROTULO_URGENCIA[valor] ?? valor;
  }
}

@Pipe({ name: 'rotuloStatus' })
export class RotuloStatusPipe implements PipeTransform {
  transform(valor: StatusChamado): string {
    return ROTULO_STATUS[valor] ?? valor;
  }
}

@Pipe({ name: 'rotuloPerfil' })
export class RotuloPerfilPipe implements PipeTransform {
  transform(valor: Perfil): string {
    return ROTULO_PERFIL[valor] ?? valor;
  }
}
