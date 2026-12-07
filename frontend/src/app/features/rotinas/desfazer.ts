import { Injectable, inject } from '@angular/core';
import { RotinaService } from '../../core/api/rotina.service';
import { NotificacaoService } from '../../core/notificacao/notificacao.service';
import { OcorrenciaResolvida } from './dialogo-ocorrencia';

/** Tempo para desfazer depois de marcar como feita ou pular. */
export const DESFAZER_MS = 8000;

/** Aviso de sucesso com "Desfazer" (reabre o período) depois de concluir ou pular. */
@Injectable({ providedIn: 'root' })
export class DesfazerOcorrencia {
  private readonly rotinas = inject(RotinaService);
  private readonly notificacao = inject(NotificacaoService);

  avisar(resultado: OcorrenciaResolvida, aoMudar: () => void): void {
    const mensagem = resultado.modo === 'concluir' ? 'Rotina marcada como feita.' : 'Período pulado.';
    this.notificacao.sucesso(mensagem, {
      duracaoMs: DESFAZER_MS,
      acao: {
        rotulo: 'Desfazer',
        executar: () =>
          this.rotinas.reabrir(resultado.ocorrenciaId).subscribe({
            next: () => {
              this.notificacao.sucesso('Desfeito: o período voltou a ficar em aberto.');
              aoMudar();
            },
            error: (erro: unknown) => this.notificacao.erro(erro),
          }),
      },
    });
  }
}
