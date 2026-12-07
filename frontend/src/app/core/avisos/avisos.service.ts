import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { urlApi } from '../api/parametros';

export type TipoAviso = 'PROXIMA' | 'VENCE_HOJE' | 'ATRASADA';

/** Aviso do sino (por enquanto, só das rotinas). */
export interface Aviso {
  id: number;
  tipo: TipoAviso;
  chamadoId: number;
  titulo: string;
  mensagem: string;
  dia: string;
  criadaEm: string;
  lida: boolean;
  /** O período já foi feito ou justificado: o aviso fica só como registro. */
  resolvida: boolean;
}

export interface CaixaDeAvisos {
  itens: Aviso[];
  naoLidas: number;
}

/**
 * Estado do sino. Abrir a caixa também faz o backend conferir os prazos das rotinas (no máximo a
 * cada 10 minutos), o que cobre os dias em que o job das 7h não rodou.
 */
@Injectable({ providedIn: 'root' })
export class AvisosService {
  private readonly http = inject(HttpClient);
  private readonly url = urlApi('/notificacoes');
  private readonly _caixa = signal<CaixaDeAvisos>({ itens: [], naoLidas: 0 });

  readonly itens = computed(() => this._caixa().itens);
  readonly naoLidas = computed(() => this._caixa().naoLidas);

  carregar(): Observable<CaixaDeAvisos> {
    return this.http.get<CaixaDeAvisos>(this.url).pipe(tap((caixa) => this._caixa.set(caixa)));
  }

  marcarComoLida(aviso: Aviso): Observable<void> {
    return this.http.post<void>(`${this.url}/${aviso.id}/lida`, null).pipe(
      tap(() =>
        this._caixa.update((caixa) => ({
          itens: caixa.itens.map((item) => (item.id === aviso.id ? { ...item, lida: true } : item)),
          naoLidas: aviso.lida || aviso.resolvida ? caixa.naoLidas : Math.max(0, caixa.naoLidas - 1),
        })),
      ),
    );
  }

  marcarTodasComoLidas(): Observable<void> {
    return this.http.post<void>(`${this.url}/lidas`, null).pipe(
      tap(() => this._caixa.update((caixa) => ({ itens: caixa.itens.map((item) => ({ ...item, lida: true })), naoLidas: 0 }))),
    );
  }

  /** Ao sair: o próximo usuário não pode ver os avisos do anterior. */
  limpar(): void {
    this._caixa.set({ itens: [], naoLidas: 0 });
  }
}
