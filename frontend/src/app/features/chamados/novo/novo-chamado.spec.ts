import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ChamadoService } from '../../../core/api/chamado.service';
import { ProjetoService } from '../../../core/api/projeto.service';
import { RotinaService } from '../../../core/api/rotina.service';
import { UsuarioService } from '../../../core/api/usuario.service';
import { chamado, pagina } from '../../../testes/dados';
import { NovoChamado } from './novo-chamado';

describe('NovoChamado', () => {
  async function montar(tipo?: string) {
    const chamados = { listar: vi.fn(() => of(pagina([]))), criar: vi.fn(() => of(chamado(42))) };
    const prever = vi.fn(() => of({ valida: true, erros: [], rotulo: 'Semanal · seg', frase: 'Toda segunda', proximas: ['2026-12-14'] }));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ChamadoService, useValue: chamados },
        { provide: RotinaService, useValue: { prever } },
        { provide: ProjetoService, useValue: { listarParaSelecao: () => of([{ id: 1, nome: 'Projeto', arquivado: false }]) } },
        { provide: UsuarioService, useValue: { listarAtivos: () => of([]) } },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(NovoChamado);
    fixture.componentRef.setInput('projetoId', '1');
    if (tipo) {
      fixture.componentRef.setInput('tipo', tipo);
    }
    await fixture.whenStable();
    return { fixture, chamados, prever, elemento: fixture.nativeElement as HTMLElement };
  }

  function preencher(elemento: HTMLElement, seletor: string, valor: string): void {
    const campo = elemento.querySelector(seletor) as HTMLInputElement;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
  }

  it('vindo da aba Rotinas, já abre como rotina, com a periodicidade e sem posição na fila', async () => {
    const { elemento } = await montar('ROTINA');
    expect(elemento.querySelector('h1')!.textContent).toContain('Nova rotina');
    expect(elemento.querySelector('#nova-rotina-periodicidade')).not.toBeNull();
    expect(elemento.querySelector('#posicao')).toBeNull();
  });

  it('cria a rotina com a configuração escolhida', async () => {
    const { fixture, chamados, elemento } = await montar('ROTINA');
    preencher(elemento, '#titulo', 'Backup semanal');
    fixture.componentInstance['formulario'].controls.descricao.setValue('Conferir o backup.');
    Array.from(elemento.querySelectorAll('.dias .chip'))
      .find((b) => b.textContent!.trim() === 'seg')!
      .dispatchEvent(new Event('click'));
    await fixture.whenStable();

    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(chamados.criar).toHaveBeenCalledWith(
      expect.objectContaining({
        titulo: 'Backup semanal',
        tipo: 'ROTINA',
        posicao: null,
        rotina: expect.objectContaining({ periodicidade: 'SEMANAL', diasDaSemana: ['MONDAY'] }),
      }),
    );
  });

  it('semanal sem dia marcado não envia', async () => {
    const { fixture, chamados, elemento } = await montar('ROTINA');
    preencher(elemento, '#titulo', 'Backup');
    fixture.componentInstance['formulario'].controls.descricao.setValue('x');
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    expect(chamados.criar).not.toHaveBeenCalled();
    expect(elemento.textContent).toContain('Marque pelo menos um dia da semana.');
  });

  it('chamado pontual não leva configuração de rotina', async () => {
    const { fixture, chamados, elemento } = await montar();
    preencher(elemento, '#titulo', 'Erro no login');
    fixture.componentInstance['formulario'].controls.descricao.setValue('x');
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    expect(chamados.criar).toHaveBeenCalledWith(expect.objectContaining({ tipo: 'PONTUAL', rotina: null }));
  });
});
