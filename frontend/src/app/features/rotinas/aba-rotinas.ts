import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { RotinaCard, RotinasDoProjeto } from '../../core/models/rotina';
import { Esqueleto } from '../../shared/componentes/esqueleto';
import { MudancaDeFiltro } from '../chamados/filtros/filtros-chamados';
import { ParametrosLista } from '../chamados/lista/filtro-url';
import { CardRotina } from './card-rotina';
import { DesfazerOcorrencia } from './desfazer';
import { DialogoOcorrencia, ModoDialogo, OcorrenciaResolvida, PedidoDeOcorrencia } from './dialogo-ocorrencia';
import { FiltrosRotinas, temFiltrosDeRotina } from './filtros-rotinas';
import { GRUPOS } from './textos';

/** Aba Rotinas da fila do projeto: filtros, grupos por situação e ações rápidas dos cards. */
@Component({
  selector: 'app-aba-rotinas',
  imports: [RouterLink, CardRotina, DialogoOcorrencia, FiltrosRotinas, Esqueleto],
  templateUrl: './aba-rotinas.html',
  styleUrl: './aba-rotinas.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AbaRotinas {
  readonly projetoId = input.required<number>();
  readonly parametros = input.required<ParametrosLista>();
  readonly dados = input<RotinasDoProjeto | undefined>();
  readonly carregando = input(false);
  readonly erro = input<string | null>(null);

  readonly filtrar = output<MudancaDeFiltro>();
  readonly limpar = output<void>();
  /** Algo mudou no servidor: a página recarrega a lista. */
  readonly alterado = output<void>();

  private readonly desfazer = inject(DesfazerOcorrencia);
  protected readonly pedido = signal<PedidoDeOcorrencia | null>(null);
  protected readonly pausadasAbertas = signal(false);
  protected readonly filtrada = computed(() => temFiltrosDeRotina(this.parametros()));

  protected readonly grupos = computed(() => {
    const itens = this.dados()?.itens ?? [];
    return GRUPOS.map((grupo) => ({ ...grupo, itens: itens.filter((c) => grupo.situacoes.includes(c.situacao)) })).filter(
      (grupo) => grupo.itens.length > 0,
    );
  });

  protected abrir(modo: ModoDialogo, card: RotinaCard): void {
    if (card.ocorrenciaAtual) {
      this.pedido.set({ modo, titulo: card.titulo, ocorrencia: card.ocorrenciaAtual });
    }
  }

  protected resolvido(resultado: OcorrenciaResolvida): void {
    this.pedido.set(null);
    this.alterado.emit();
    this.desfazer.avisar(resultado, () => this.alterado.emit());
  }
}
