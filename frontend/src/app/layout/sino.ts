import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, ElementRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { catchError, of, switchMap, timer } from 'rxjs';
import { Aviso, AvisosService, TipoAviso } from '../core/avisos/avisos.service';
import { NotificacaoService } from '../core/notificacao/notificacao.service';
import { TempoRelativoPipe } from '../shared/formatos';

/** A cada 5 minutos o sino confere se há avisos novos. */
export const INTERVALO_AVISOS_MS = 5 * 60_000;

const ICONE: Record<TipoAviso, string> = { PROXIMA: '⏳', VENCE_HOJE: '⏰', ATRASADA: '⚠' };
const ROTULO: Record<TipoAviso, string> = { PROXIMA: 'Vence em breve', VENCE_HOJE: 'Vence hoje', ATRASADA: 'Atrasada' };

/** Sino do cabeçalho: contador de não lidas e painel com os avisos das rotinas. */
@Component({
  selector: 'app-sino',
  imports: [DatePipe, TempoRelativoPipe],
  template: `
    <button
      type="button"
      class="btn btn-fantasma sino"
      [attr.aria-expanded]="aberto()"
      aria-controls="painel-avisos"
      (click)="alternar()"
      [attr.title]="avisos.naoLidas() ? avisos.naoLidas() + ' aviso(s) não lido(s)' : 'Avisos'"
    >
      <span aria-hidden="true">🔔</span>
      @if (avisos.naoLidas() > 0) {
        <span class="contador">{{ avisos.naoLidas() > 99 ? '99+' : avisos.naoLidas() }}</span>
      }
      <span class="sr-only">Avisos{{ avisos.naoLidas() ? ': ' + avisos.naoLidas() + ' não lido(s)' : '' }}</span>
    </button>

    @if (aberto()) {
      <section id="painel-avisos" class="painel" aria-labelledby="titulo-avisos" (keydown.escape)="fechar(true)">
        <header>
          <h2 id="titulo-avisos">Avisos</h2>
          @if (avisos.naoLidas() > 0) {
            <button type="button" class="btn btn-fantasma btn-pequeno" (click)="marcarTodas()">Marcar todas como lidas</button>
          }
        </header>
        <ul>
          @for (aviso of avisos.itens(); track aviso.id) {
            <li>
              <button
                type="button"
                class="aviso"
                [class.nao-lida]="!aviso.lida && !aviso.resolvida"
                [class.resolvida]="aviso.resolvida"
                [class]="'t-' + aviso.tipo.toLowerCase()"
                (click)="abrir(aviso)"
              >
                <span class="icone" aria-hidden="true">{{ ICONE[aviso.tipo] }}</span>
                <span class="texto">
                  <span class="tipo">
                    {{ ROTULO[aviso.tipo] }}
                    @if (aviso.resolvida) {
                      · <span class="ok">✓ resolvido</span>
                    } @else if (!aviso.lida) {
                      <span class="sr-only">(não lido)</span>
                    }
                  </span>
                  <strong><span aria-hidden="true" class="rotina">↻</span> {{ aviso.titulo }}</strong>
                  <span class="mensagem">{{ aviso.mensagem }}</span>
                  <time [attr.datetime]="aviso.criadaEm" [title]="aviso.criadaEm | date: 'dd/MM/yyyy HH:mm'">
                    {{ aviso.criadaEm | tempoRelativo }}
                  </time>
                </span>
                @if (!aviso.lida && !aviso.resolvida) {
                  <span class="ponto" aria-hidden="true"></span>
                }
              </button>
            </li>
          } @empty {
            <li class="vazio">Nenhum aviso. Os prazos das rotinas em que você é responsável aparecem aqui.</li>
          }
        </ul>
      </section>
    }
  `,
  styles: `
    :host { position: relative; display: inline-flex; }
    .sino { position: relative; min-width: 38px; padding: 0 8px; font-size: 1.05rem; }
    .contador {
      position: absolute; top: 0; right: -2px; min-width: 18px; height: 18px; padding: 0 5px;
      border-radius: 999px; background: var(--cor-estado-atrasada); color: #fff;
      font-size: 0.7rem; font-weight: 700; line-height: 18px; text-align: center;
    }
    .painel {
      position: absolute; top: calc(100% + 8px); right: 0; z-index: 40;
      width: min(380px, calc(100vw - 24px)); max-height: min(520px, calc(100dvh - 90px)); overflow-y: auto;
      border: 1px solid var(--cor-borda); border-radius: var(--raio); background: var(--cor-painel); box-shadow: var(--sombra);
    }
    header { position: sticky; top: 0; display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 10px 12px; border-bottom: 1px solid var(--cor-borda); background: var(--cor-painel); }
    h2 { margin: 0; font-size: 1rem; }
    ul { margin: 0; padding: 0; list-style: none; }
    li + li { border-top: 1px solid var(--cor-borda); }
    .aviso {
      display: grid; grid-template-columns: auto 1fr auto; gap: 10px; width: 100%; padding: 10px 12px;
      border: none; background: transparent; color: var(--cor-texto); font: inherit; text-align: left; cursor: pointer;
    }
    .aviso:hover, .aviso:focus-visible { background: color-mix(in srgb, var(--cor-superficie) 25%, transparent); }
    .aviso.nao-lida { background: color-mix(in srgb, var(--cor-rotina) 8%, transparent); }
    .icone { width: 1.4em; font-size: 1.1rem; line-height: 1.4; text-align: center; }
    .t-atrasada .icone { color: var(--cor-estado-atrasada); }
    .t-vence_hoje .icone, .t-proxima .icone { color: var(--cor-estado-alerta); }
    .texto { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
    .tipo { color: var(--cor-texto-suave); font-size: 0.75rem; font-weight: 600; text-transform: uppercase; letter-spacing: 0.04em; }
    strong { overflow-wrap: anywhere; }
    .rotina { color: var(--cor-rotina); }
    .mensagem { font-size: 0.85rem; }
    time { color: var(--cor-texto-suave); font-size: 0.75rem; }
    .resolvida { opacity: 0.65; }
    .ok { color: var(--cor-estado-em-dia); text-transform: none; }
    .ponto { width: 8px; height: 8px; margin-top: 6px; border-radius: 50%; background: var(--cor-rotina); }
    .vazio { padding: 20px 12px; color: var(--cor-texto-suave); font-size: 0.9rem; text-align: center; }
  `,
  host: { '(document:click)': 'cliqueFora($event)' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Sino {
  protected readonly avisos = inject(AvisosService);
  private readonly notificacao = inject(NotificacaoService);
  private readonly router = inject(Router);
  private readonly elemento = inject(ElementRef<HTMLElement>);
  protected readonly aberto = signal(false);
  protected readonly ICONE = ICONE;
  protected readonly ROTULO = ROTULO;

  constructor() {
    // Ao entrar e a cada 5 minutos; uma falha (ex.: servidor acordando) não derruba o sino.
    timer(0, INTERVALO_AVISOS_MS)
      .pipe(
        switchMap(() => this.avisos.carregar().pipe(catchError(() => of(null)))),
        takeUntilDestroyed(),
      )
      .subscribe();
  }

  protected alternar(): void {
    if (this.aberto()) {
      this.fechar();
      return;
    }
    this.aberto.set(true);
    this.avisos.carregar().subscribe({ error: () => undefined });
  }

  protected fechar(devolverFoco = false): void {
    this.aberto.set(false);
    if (devolverFoco) {
      (this.elemento.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.sino')?.focus();
    }
  }

  protected cliqueFora(evento: MouseEvent): void {
    if (this.aberto() && !(this.elemento.nativeElement as HTMLElement).contains(evento.target as Node)) {
      this.fechar();
    }
  }

  protected abrir(aviso: Aviso): void {
    this.fechar();
    if (!aviso.lida) {
      this.avisos.marcarComoLida(aviso).subscribe({ error: (erro: unknown) => this.notificacao.erro(erro) });
    }
    void this.router.navigate(['/chamados', aviso.chamadoId]);
  }

  protected marcarTodas(): void {
    this.avisos.marcarTodasComoLidas().subscribe({ error: (erro: unknown) => this.notificacao.erro(erro) });
  }
}
