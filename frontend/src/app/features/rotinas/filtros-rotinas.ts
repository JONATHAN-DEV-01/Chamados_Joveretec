import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { debounceTime, distinctUntilChanged, map } from 'rxjs';
import { UsuarioService } from '../../core/api/usuario.service';
import { AuthService } from '../../core/auth/auth.service';
import { PERIODICIDADES, Periodicidade, SITUACOES, SituacaoRotina } from '../../core/models/rotina';
import { ATRASO_BUSCA_MS } from '../../shared/busca-com-atraso';
import { listaDeApoio } from '../../shared/carregamento';
import { ROTULO_PERIODICIDADE, ROTULO_SITUACAO } from '../../shared/rotulos';
import { MudancaDeFiltro } from '../chamados/filtros/filtros-chamados';
import { ParametrosLista, SEM_RESPONSAVEL, alternar, lerLista } from '../chamados/lista/filtro-url';

/** Filtros da aba Rotinas: busca, responsável, periodicidade e situação (todos na URL). */
@Component({
  selector: 'app-filtros-rotinas',
  imports: [ReactiveFormsModule],
  template: `
    <section class="cartao filtros" aria-label="Filtros das rotinas">
      <div class="linha">
        <div class="campo">
          <label for="busca-rotinas">Buscar</label>
          <input id="busca-rotinas" type="search" placeholder="Título ou descrição" [formControl]="campoBusca" />
        </div>
        <div class="campo">
          <label for="filtro-responsavel-rotinas">Responsável</label>
          <select id="filtro-responsavel-rotinas" (change)="filtrar.emit({ responsavel: valorSelect($event) })">
            <option value="">Todos</option>
            @if (usuarioLogado(); as eu) {
              <option [value]="eu.id" [selected]="String(eu.id) === parametros().responsavel">Eu ({{ eu.nome }})</option>
            }
            <option [value]="SEM_RESPONSAVEL" [selected]="parametros().responsavel === SEM_RESPONSAVEL">Sem responsável</option>
            @for (usuario of usuarios(); track usuario.id) {
              @if (usuario.id !== usuarioLogado()?.id) {
                <option [value]="usuario.id" [selected]="String(usuario.id) === parametros().responsavel">{{ usuario.nome }}</option>
              }
            }
          </select>
        </div>
        <div class="campo">
          <label for="filtro-periodicidade">Periodicidade</label>
          <select id="filtro-periodicidade" (change)="filtrar.emit({ periodicidade: valorSelect($event) })">
            <option value="">Todas</option>
            @for (p of PERIODICIDADES; track p) {
              <option [value]="p" [selected]="parametros().periodicidade === p">{{ ROTULO_PERIODICIDADE[p] }}</option>
            }
          </select>
        </div>
      </div>
      <div class="linha-chips">
        <div class="grupo" role="group" aria-labelledby="rotulo-situacao">
          <span id="rotulo-situacao" class="rotulo">Situação</span>
          @for (s of SITUACOES; track s) {
            <button type="button" class="chip" [attr.aria-pressed]="situacoes().includes(s)" (click)="alternarSituacao(s)">
              {{ ROTULO_SITUACAO[s] }}
            </button>
          }
        </div>
        @if (temFiltros()) {
          <button type="button" class="btn btn-fantasma btn-pequeno limpar" (click)="limparTudo()">Limpar filtros</button>
        }
      </div>
    </section>
  `,
  styles: `
    .filtros { display: flex; flex-direction: column; gap: 14px; margin-bottom: var(--espaco); }
    .linha { display: grid; grid-template-columns: minmax(220px, 2fr) repeat(2, minmax(160px, 1fr)); gap: 12px; }
    .linha-chips { display: flex; flex-wrap: wrap; align-items: center; gap: 12px 24px; }
    .grupo { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
    .grupo .rotulo { margin-right: 4px; }
    .limpar { margin-left: auto; }
    @media (max-width: 760px) { .linha { grid-template-columns: 1fr; } .limpar { margin-left: 0; } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FiltrosRotinas {
  readonly parametros = input.required<ParametrosLista>();
  readonly filtrar = output<MudancaDeFiltro>();
  readonly limpar = output<void>();

  protected readonly PERIODICIDADES = PERIODICIDADES;
  protected readonly SITUACOES = SITUACOES;
  protected readonly ROTULO_PERIODICIDADE = ROTULO_PERIODICIDADE;
  protected readonly ROTULO_SITUACAO = ROTULO_SITUACAO;
  protected readonly SEM_RESPONSAVEL = SEM_RESPONSAVEL;
  protected readonly String = String;
  protected readonly usuarioLogado = inject(AuthService).usuario;
  protected readonly usuarios = listaDeApoio(inject(UsuarioService).listarAtivos());

  protected readonly situacoes = computed(() => lerLista<SituacaoRotina>(this.parametros().situacao, SITUACOES));
  protected readonly temFiltros = computed(() => temFiltrosDeRotina(this.parametros()));
  protected readonly campoBusca = new FormControl('', { nonNullable: true });

  constructor() {
    effect(() => {
      const busca = this.parametros().busca ?? '';
      if (busca !== this.campoBusca.value) {
        this.campoBusca.setValue(busca, { emitEvent: false });
      }
    });
    this.campoBusca.valueChanges
      .pipe(debounceTime(ATRASO_BUSCA_MS), map((t) => t.trim()), distinctUntilChanged(), takeUntilDestroyed())
      .subscribe((texto) => this.filtrar.emit({ busca: texto || null }));
  }

  protected alternarSituacao(situacao: SituacaoRotina): void {
    this.filtrar.emit({ situacao: alternar(this.situacoes(), situacao) });
  }

  protected limparTudo(): void {
    this.campoBusca.setValue('', { emitEvent: false });
    this.limpar.emit();
  }

  protected valorSelect(evento: Event): string | null {
    return (evento.target as HTMLSelectElement).value || null;
  }
}

export function temFiltrosDeRotina(p: ParametrosLista): boolean {
  return !!(p.busca || p.responsavel || p.periodicidade || p.situacao);
}

/** Periodicidade da URL, se for válida. */
export function periodicidadeDa(p: ParametrosLista): Periodicidade[] {
  return lerLista<Periodicidade>(p.periodicidade, PERIODICIDADES);
}
