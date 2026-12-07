import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiErro } from '../../core/api/api-erro';
import { RotinaService } from '../../core/api/rotina.service';
import { AuthService } from '../../core/auth/auth.service';
import { Ocorrencia, RotinaDetalhe } from '../../core/models/rotina';
import { NotificacaoService } from '../../core/notificacao/notificacao.service';
import { carregarComParametros } from '../../shared/carregamento';
import { BadgeRotina } from '../../shared/componentes/badge-rotina';
import { BotaoConfirmar } from '../../shared/componentes/botao-confirmar';
import { Paginacao } from '../../shared/componentes/paginacao';
import { ROTULO_STATUS_OCORRENCIA } from '../../shared/rotulos';
import { CamposPeriodicidade } from './campos-periodicidade';
import { DesfazerOcorrencia } from './desfazer';
import { DialogoOcorrencia, ModoDialogo, OcorrenciaResolvida, PedidoDeOcorrencia } from './dialogo-ocorrencia';
import { FormularioPeriodicidade, criarFormularioPeriodicidade, paraConfiguracao } from './periodicidade';
import { ICONE_SITUACAO, SIMBOLO_TRILHA, avisosDoCard, dataCompleta, textoSituacao } from './textos';

const TAMANHO_HISTORICO = 10;

/**
 * Parte "rotina" do detalhe do chamado: configuração, próximas datas, períodos (com desfazer),
 * ações de vigência (pausar, retomar, encerrar, reativar) e edição da periodicidade.
 */
@Component({
  selector: 'app-secao-rotina',
  imports: [DatePipe, BadgeRotina, BotaoConfirmar, Paginacao, CamposPeriodicidade, DialogoOcorrencia],
  templateUrl: './secao-rotina.html',
  styleUrl: './secao-rotina.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SecaoRotina {
  readonly chamadoId = input.required<number>();
  /** Falso em projeto arquivado. */
  readonly podeAlterar = input(true);
  /** Algo mudou (período, vigência, periodicidade): o detalhe recarrega o chamado e o histórico. */
  readonly alterado = output<void>();

  private readonly rotinas = inject(RotinaService);
  private readonly notificacao = inject(NotificacaoService);
  private readonly desfazer = inject(DesfazerOcorrencia);
  private readonly auth = inject(AuthService);
  protected readonly isAdmin = this.auth.isAdmin;

  protected readonly dataCompleta = dataCompleta;
  protected readonly ROTULO_STATUS_OCORRENCIA = ROTULO_STATUS_OCORRENCIA;
  protected readonly SIMBOLO_TRILHA = SIMBOLO_TRILHA;

  protected readonly carregamento = carregarComParametros(this.chamadoId, (id) => this.rotinas.buscar(id));
  private readonly paginaHistorico = signal(0);
  private readonly parametrosHistorico = computed(() => ({ id: this.chamadoId(), pagina: this.paginaHistorico() }));
  protected readonly historico = carregarComParametros(this.parametrosHistorico, ({ id, pagina }) =>
    this.rotinas.ocorrencias(id, { pagina, tamanho: TAMANHO_HISTORICO }),
  );

  protected readonly situacao = computed(() => {
    const d = this.carregamento.dados();
    return d ? { icone: ICONE_SITUACAO[d.cartao.situacao], texto: textoSituacao(d.cartao), avisos: avisosDoCard(d.cartao) } : null;
  });
  protected readonly acionavel = computed(() => {
    const d = this.carregamento.dados();
    return (
      !!d && this.podeAlterar() && !d.encerrada && d.cartao.situacao !== 'PAUSADA' && d.cartao.ocorrenciaAtual?.status === 'PENDENTE'
    );
  });

  protected readonly pedido = signal<PedidoDeOcorrencia | null>(null);
  protected readonly editando = signal<FormularioPeriodicidade | null>(null);
  protected readonly salvando = signal(false);
  protected readonly conflito = signal(false);

  protected abrir(modo: ModoDialogo): void {
    const d = this.carregamento.dados();
    if (d?.cartao.ocorrenciaAtual) {
      this.pedido.set({ modo, titulo: d.cartao.titulo, ocorrencia: d.cartao.ocorrenciaAtual });
    }
  }

  /** Qualquer período em aberto pode ser feito (com atraso) ou justificado, inclusive os não realizados. */
  protected podeResolver(ocorrencia: Ocorrencia): boolean {
    const d = this.carregamento.dados();
    return this.podeAlterar() && !!d && !d.encerrada && (ocorrencia.status === 'PENDENTE' || ocorrencia.status === 'NAO_REALIZADA');
  }

  protected abrirPara(modo: ModoDialogo, ocorrencia: Ocorrencia): void {
    const d = this.carregamento.dados();
    if (d) {
      this.pedido.set({ modo, titulo: d.cartao.titulo, ocorrencia });
    }
  }

  protected resolvido(resultado: OcorrenciaResolvida): void {
    this.pedido.set(null);
    this.recarregar();
    this.desfazer.avisar(resultado, () => this.recarregar());
  }

  /** Desfazer no histórico: só quem concluiu/pulou, ou um administrador (o backend confere). */
  protected podeDesfazer(ocorrencia: Ocorrencia): boolean {
    const resolvida = ocorrencia.status === 'CONCLUIDA' || ocorrencia.status === 'CONCLUIDA_COM_ATRASO' || ocorrencia.status === 'NAO_APLICAVEL';
    const minha = ocorrencia.concluidaPor?.id === this.auth.usuario()?.id;
    return this.podeAlterar() && !this.carregamento.dados()?.encerrada && resolvida && (minha || this.isAdmin());
  }

  protected desfazerOcorrencia(ocorrencia: Ocorrencia): void {
    this.rotinas.reabrir(ocorrencia.id).subscribe({
      next: () => {
        this.notificacao.sucesso('Desfeito: o período voltou a ficar em aberto.');
        this.recarregar();
      },
      error: (erro: unknown) => this.notificacao.erro(erro),
    });
  }

  protected irParaPagina(pagina: number): void {
    this.paginaHistorico.set(pagina);
  }

  protected pausar(): void {
    this.executar((id) => this.rotinas.pausar(id), 'Rotina pausada: nenhum período novo até retomar.');
  }

  protected retomar(): void {
    this.executar((id) => this.rotinas.retomar(id), 'Rotina retomada.');
  }

  protected encerrar(): void {
    this.executar((id) => this.rotinas.encerrar(id), 'Rotina encerrada.');
  }

  protected reativar(): void {
    this.executar((id) => this.rotinas.reativar(id), 'Rotina reativada a partir de hoje.');
  }

  protected editar(detalhe: RotinaDetalhe): void {
    this.conflito.set(false);
    this.editando.set(criarFormularioPeriodicidade(detalhe.configuracao));
  }

  protected salvarEdicao(): void {
    const formulario = this.editando();
    const detalhe = this.carregamento.dados();
    if (!formulario || !detalhe) {
      return;
    }
    if (formulario.invalid) {
      formulario.markAllAsTouched();
      return;
    }
    this.salvando.set(true);
    this.rotinas.editar(this.chamadoId(), paraConfiguracao(formulario), detalhe.versao).subscribe({
      next: () => {
        this.salvando.set(false);
        this.editando.set(null);
        this.notificacao.sucesso('Periodicidade atualizada. Os períodos futuros foram recalculados.');
        this.recarregar();
      },
      error: (erro: unknown) => {
        this.salvando.set(false);
        if (erro instanceof ApiErro && erro.status === 409) {
          this.conflito.set(true);
        } else {
          this.notificacao.erro(erro);
        }
      },
    });
  }

  protected recarregarAposConflito(): void {
    this.editando.set(null);
    this.conflito.set(false);
    this.recarregar();
  }

  private executar(acao: (id: number) => Observable<RotinaDetalhe>, sucesso: string): void {
    this.salvando.set(true);
    acao(this.chamadoId()).subscribe({
      next: () => {
        this.salvando.set(false);
        this.notificacao.sucesso(sucesso);
        this.recarregar();
      },
      error: (erro: unknown) => {
        this.salvando.set(false);
        this.notificacao.erro(erro);
      },
    });
  }

  private recarregar(): void {
    this.carregamento.recarregar();
    this.historico.recarregar();
    this.alterado.emit();
  }
}
