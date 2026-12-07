import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { RotinaCard, RotinasDoProjeto, SituacaoRotina } from '../../core/models/rotina';
import { ICONE_SITUACAO, textoSituacao } from '../rotinas/textos';

/** Quantas rotinas o card mostra; o resto fica no link para a fila. */
export const LIMITE_MINHAS_ROTINAS = 5;

const CLASSE: Record<SituacaoRotina, string> = {
  ATRASADA: 'atrasada',
  NAO_REALIZADA: 'atrasada',
  VENCE_HOJE: 'alerta',
  PROXIMA: 'alerta',
  EM_DIA: 'em-dia',
  PAUSADA: 'neutro',
};

/**
 * Card "Minhas rotinas" do Dashboard: as rotinas em que o usuário é responsável, das mais urgentes
 * para as menos. As rotinas ficam fora dos gráficos de chamados (estão sempre "Aberto").
 */
@Component({
  selector: 'app-minhas-rotinas',
  imports: [RouterLink],
  template: `
    <div class="topo">
      <div>
        <h2 id="titulo-minhas-rotinas"><span class="icone-rotina" aria-hidden="true">↻</span> Minhas rotinas</h2>
        <p class="dica">Rotinas em que você é responsável. Não entram nos gráficos de chamados.</p>
      </div>
      @if (dados().comPendencia > 0) {
        <p class="pendencias">
          <span aria-hidden="true">⚠</span>
          {{ dados().comPendencia === 1 ? '1 com pendência' : dados().comPendencia + ' com pendência' }}
        </p>
      }
    </div>
    @if (visiveis().length) {
      <ul class="lista" aria-labelledby="titulo-minhas-rotinas">
        @for (rotina of visiveis(); track rotina.id) {
          <li>
            <a [routerLink]="['/chamados', rotina.id]">
              <span class="estado" [class]="'estado estado-' + classe(rotina)">
                <span aria-hidden="true">{{ ICONE[rotina.situacao] }}</span>
                {{ texto(rotina) }}
              </span>
              <span class="titulo"><span class="icone-rotina" aria-hidden="true">↻</span> {{ rotina.titulo }}</span>
              <span class="rotulo texto-suave">{{ rotina.rotulo }}</span>
            </a>
          </li>
        }
      </ul>
      @if (dados().total > visiveis().length) {
        <p class="mais texto-suave">e mais {{ dados().total - visiveis().length }}. Veja todas na aba Rotinas da fila.</p>
      }
    } @else {
      <p class="vazio">Nenhuma rotina com você como responsável.</p>
    }
  `,
  styles: `
    .topo { display: flex; flex-wrap: wrap; align-items: flex-start; justify-content: space-between; gap: 8px; }
    h2 { margin-bottom: 0; }
    .icone-rotina { color: var(--cor-rotina); }
    .dica { margin: 0 0 12px; }
    .pendencias { margin: 0; padding: 2px 10px; border-radius: 999px; background: color-mix(in srgb, var(--cor-estado-atrasada) 18%, transparent); color: var(--cor-texto); font-size: 0.85rem; font-weight: 600; }
    .pendencias span { color: var(--cor-estado-atrasada); }
    .lista { display: flex; flex-direction: column; margin: 0; padding: 0; list-style: none; }
    li + li { border-top: 1px solid var(--cor-borda); }
    a { display: grid; grid-template-columns: 200px minmax(0, 1fr) auto; gap: 4px 12px; align-items: center; padding: 8px 0; color: var(--cor-texto); text-decoration: none; }
    a:hover .titulo, a:focus-visible .titulo { text-decoration: underline; }
    .estado { overflow: hidden; font-size: 0.85rem; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
    .estado-atrasada span { color: var(--cor-estado-atrasada); }
    .estado-alerta span { color: var(--cor-estado-alerta); }
    .estado-em-dia span { color: var(--cor-estado-em-dia); }
    .estado-neutro span { color: var(--cor-estado-neutro); }
    .titulo { overflow-wrap: anywhere; }
    .rotulo { font-size: 0.8rem; text-align: right; }
    .mais, .vazio { margin: 8px 0 0; font-size: 0.85rem; }
    @media (max-width: 640px) {
      a { grid-template-columns: minmax(0, 1fr); }
      .rotulo { text-align: left; }
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MinhasRotinas {
  readonly dados = input.required<RotinasDoProjeto>();
  protected readonly visiveis = computed(() => this.dados().itens.slice(0, LIMITE_MINHAS_ROTINAS));
  protected readonly ICONE = ICONE_SITUACAO;

  protected texto(rotina: RotinaCard): string {
    return textoSituacao(rotina);
  }

  protected classe(rotina: RotinaCard): string {
    return CLASSE[rotina.situacao];
  }
}
