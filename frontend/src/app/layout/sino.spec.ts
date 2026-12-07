import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { HttpClient } from '@angular/common/http';
import { Aviso, CaixaDeAvisos } from '../core/avisos/avisos.service';
import { Sino } from './sino';

function aviso(id: number, extra: Partial<Aviso> = {}): Aviso {
  return {
    id,
    tipo: 'ATRASADA',
    chamadoId: 50 + id,
    titulo: `Backup ${id}`,
    mensagem: 'Atrasada há 1 dia (prazo 06/12/2026).',
    dia: '2026-12-07',
    criadaEm: '2026-12-07T10:00:00Z',
    lida: false,
    resolvida: false,
    ...extra,
  };
}

describe('Sino', () => {
  async function montar(caixa: CaixaDeAvisos) {
    const http = {
      get: vi.fn(() => of(caixa)),
      post: vi.fn(() => of(undefined)),
    };
    // O serviço real com um HttpClient falso: testa também a atualização local do contador.
    TestBed.configureTestingModule({ providers: [provideRouter([]), { provide: HttpClient, useValue: http }] });
    const fixture = TestBed.createComponent(Sino);
    await fixture.whenStable();
    return { fixture, http, elemento: fixture.nativeElement as HTMLElement };
  }

  it('mostra o contador com texto para leitores de tela e busca os avisos ao entrar', async () => {
    const { elemento, http } = await montar({ itens: [aviso(1), aviso(2)], naoLidas: 2 });
    expect(http.get).toHaveBeenCalledTimes(1);
    expect(elemento.querySelector('.contador')!.textContent!.trim()).toBe('2');
    expect(elemento.querySelector('.sino')!.textContent).toContain('2 não lido(s)');
  });

  it('abre o painel com ícone e texto do tipo; clicar marca como lido e abre o chamado', async () => {
    const { fixture, http, elemento } = await montar({ itens: [aviso(1)], naoLidas: 1 });
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    (elemento.querySelector('.sino') as HTMLButtonElement).click();
    await fixture.whenStable();

    const item = elemento.querySelector('#painel-avisos .aviso') as HTMLButtonElement;
    expect(item.textContent).toContain('Atrasada');
    expect(item.textContent).toContain('⚠');
    expect(item.textContent).toContain('↻');
    item.click();
    await fixture.whenStable();

    expect(http.post).toHaveBeenCalledWith(expect.stringContaining('/notificacoes/1/lida'), null);
    expect(navegar).toHaveBeenCalledWith(['/chamados', 51]);
    expect(elemento.querySelector('.contador')).toBeNull();
    expect(elemento.querySelector('#painel-avisos')).toBeNull();
  });

  it('marca todas como lidas', async () => {
    const { fixture, http, elemento } = await montar({ itens: [aviso(1), aviso(2)], naoLidas: 2 });
    (elemento.querySelector('.sino') as HTMLButtonElement).click();
    await fixture.whenStable();
    Array.from(elemento.querySelectorAll('button'))
      .find((b) => b.textContent!.includes('Marcar todas'))!
      .click();
    await fixture.whenStable();
    expect(http.post).toHaveBeenCalledWith(expect.stringContaining('/notificacoes/lidas'), null);
    expect(elemento.querySelector('.contador')).toBeNull();
  });

  it('aviso de período já resolvido aparece como resolvido, sem contar como pendente', async () => {
    const { fixture, elemento } = await montar({ itens: [aviso(1, { resolvida: true })], naoLidas: 0 });
    (elemento.querySelector('.sino') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(elemento.querySelector('#painel-avisos')!.textContent).toContain('✓ resolvido');
    expect(elemento.querySelector('.contador')).toBeNull();
  });
});
