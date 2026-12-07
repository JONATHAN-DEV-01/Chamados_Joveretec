import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Pagina, Paginacao } from '../models/comum';
import {
  ConcluirOcorrenciaRequest,
  ConfiguracaoRotina,
  FiltroRotinas,
  Ocorrencia,
  Previsao,
  RotinaCard,
  RotinaDetalhe,
  RotinasDoProjeto,
} from '../models/rotina';
import { parametros, urlApi } from './parametros';

@Injectable({ providedIn: 'root' })
export class RotinaService {
  private readonly http = inject(HttpClient);
  private readonly url = urlApi('/rotinas');

  /** Aba Rotinas da fila: o backend gera os períodos até hoje antes de responder. */
  listar(filtro: FiltroRotinas): Observable<RotinasDoProjeto> {
    return this.http.get<RotinasDoProjeto>(this.url, { params: parametros({ ...filtro }) });
  }

  buscar(id: number): Observable<RotinaDetalhe> {
    return this.http.get<RotinaDetalhe>(`${this.url}/${id}`);
  }

  ocorrencias(id: number, paginacao: Paginacao = {}): Observable<Pagina<Ocorrencia>> {
    return this.http.get<Pagina<Ocorrencia>>(`${this.url}/${id}/ocorrencias`, { params: parametros({ ...paginacao }) });
  }

  prever(configuracao: ConfiguracaoRotina): Observable<Previsao> {
    return this.http.post<Previsao>(`${this.url}/previsao`, configuracao);
  }

  editar(id: number, configuracao: ConfiguracaoRotina, versao: number): Observable<RotinaDetalhe> {
    return this.http.put<RotinaDetalhe>(`${this.url}/${id}`, { configuracao, versao });
  }

  pausar(id: number): Observable<RotinaDetalhe> {
    return this.http.post<RotinaDetalhe>(`${this.url}/${id}/pausar`, null);
  }

  retomar(id: number): Observable<RotinaDetalhe> {
    return this.http.post<RotinaDetalhe>(`${this.url}/${id}/retomar`, null);
  }

  encerrar(id: number): Observable<RotinaDetalhe> {
    return this.http.post<RotinaDetalhe>(`${this.url}/${id}/encerrar`, null);
  }

  /** Só administradores. */
  reativar(id: number): Observable<RotinaDetalhe> {
    return this.http.post<RotinaDetalhe>(`${this.url}/${id}/reativar`, null);
  }

  concluir(ocorrenciaId: number, requisicao: ConcluirOcorrenciaRequest): Observable<RotinaCard> {
    return this.http.post<RotinaCard>(`${this.url}/ocorrencias/${ocorrenciaId}/concluir`, requisicao);
  }

  pular(ocorrenciaId: number, justificativa: string): Observable<RotinaCard> {
    return this.http.post<RotinaCard>(`${this.url}/ocorrencias/${ocorrenciaId}/pular`, { justificativa });
  }

  /** Desfaz conclusão ou pulo (só quem fez ou um administrador). */
  reabrir(ocorrenciaId: number): Observable<RotinaCard> {
    return this.http.post<RotinaCard>(`${this.url}/ocorrencias/${ocorrenciaId}/reabrir`, null);
  }
}
