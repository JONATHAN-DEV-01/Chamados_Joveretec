import { Injectable, signal } from '@angular/core';
import { ApiErro } from '../api/api-erro';

/** Botão no aviso (ex.: "Desfazer"); clicar executa e fecha o aviso. */
export interface AcaoDoAviso {
  rotulo: string;
  executar: () => void;
}

export interface Notificacao {
  id: number;
  tipo: 'sucesso' | 'erro';
  mensagem: string;
  acao?: AcaoDoAviso;
}

export interface OpcoesDoAviso {
  acao?: AcaoDoAviso;
  duracaoMs?: number;
}

const DURACAO_MS = 4500;

/** Avisos rápidos (toasts) exibidos no canto da tela. */
@Injectable({ providedIn: 'root' })
export class NotificacaoService {
  private proximoId = 1;
  private readonly _itens = signal<Notificacao[]>([]);
  readonly itens = this._itens.asReadonly();

  sucesso(mensagem: string, opcoes: OpcoesDoAviso = {}): void {
    this.adicionar('sucesso', mensagem, opcoes);
  }

  /** Aceita texto ou qualquer erro capturado (usa a mensagem padronizada da API). */
  erro(erro: unknown): void {
    this.adicionar('erro', typeof erro === 'string' ? erro : ApiErro.mensagemDe(erro));
  }

  remover(id: number): void {
    this._itens.update((itens) => itens.filter((item) => item.id !== id));
  }

  /** Executa a ação do aviso (uma vez só) e o fecha. */
  executarAcao(id: number): void {
    const item = this._itens().find((aviso) => aviso.id === id);
    this.remover(id);
    item?.acao?.executar();
  }

  private adicionar(tipo: Notificacao['tipo'], mensagem: string, opcoes: OpcoesDoAviso = {}): void {
    const id = this.proximoId++;
    this._itens.update((itens) => [...itens, { id, tipo, mensagem, acao: opcoes.acao }]);
    setTimeout(() => this.remover(id), opcoes.duracaoMs ?? DURACAO_MS);
  }
}
