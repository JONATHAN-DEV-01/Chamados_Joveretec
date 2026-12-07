import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ChamadoService } from '../../../core/api/chamado.service';
import { RotinaService } from '../../../core/api/rotina.service';
import { RotinaDetalhe } from '../../../core/models/rotina';
import { FeedService } from '../../../core/api/feed.service';
import { ProjetoService } from '../../../core/api/projeto.service';
import { UsuarioService } from '../../../core/api/usuario.service';
import { Usuario } from '../../../core/models/usuario';
import { USUARIO_ADMIN, USUARIO_DEV, chamado, pagina, respostaLogin, rotinaCard } from '../../../testes/dados';
import { DetalheChamado } from './detalhe-chamado';

describe('DetalheChamado: excluir', () => {
  afterEach(() => sessionStorage.clear());

  async function montar(usuario: Usuario, arquivado = false) {
    sessionStorage.setItem('chamados.sessao', JSON.stringify(respostaLogin(usuario)));
    const chamados = { buscar: vi.fn(() => of(chamado(10))), excluir: vi.fn(() => of(undefined)) };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ChamadoService, useValue: chamados },
        { provide: ProjetoService, useValue: { buscar: () => of({ id: 1, nome: 'Projeto', arquivado }) } },
        { provide: UsuarioService, useValue: { listarAtivos: () => of([]) } },
        // O feed não importa aqui: qualquer consulta dele volta vazia.
        { provide: FeedService, useValue: new Proxy({}, { get: () => () => of(pagina([])) }) },
      ],
    });
    const fixture = TestBed.createComponent(DetalheChamado);
    fixture.componentRef.setInput('id', '10');
    await fixture.whenStable();
    const elemento = fixture.nativeElement as HTMLElement;
    const botao = () =>
      Array.from(elemento.querySelectorAll('button')).find((b) => /Excluir chamado|Confirmar exclusão/.test(b.textContent ?? ''));
    return { fixture, chamados, botao };
  }

  it('só o administrador vê o botão', async () => {
    expect((await montar(USUARIO_DEV)).botao()).toBeUndefined();
    TestBed.resetTestingModule();
    expect((await montar(USUARIO_ADMIN)).botao()).toBeDefined();
  });

  it('não aparece com o projeto arquivado', async () => {
    expect((await montar(USUARIO_ADMIN, true)).botao()).toBeUndefined();
  });

  it('pede confirmação, exclui e volta para a lista', async () => {
    const { fixture, chamados, botao } = await montar(USUARIO_ADMIN);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    botao()!.click();
    await fixture.whenStable();
    expect(chamados.excluir).not.toHaveBeenCalled();
    expect(botao()!.textContent).toContain('Confirmar exclusão');

    botao()!.click();
    await fixture.whenStable();
    expect(chamados.excluir).toHaveBeenCalledWith(10);
    expect(navegar).toHaveBeenCalledWith(['/chamados']);
  });
});

describe('DetalheChamado: rotina', () => {
  afterEach(() => sessionStorage.clear());

  async function montar(tipo: 'PONTUAL' | 'ROTINA') {
    sessionStorage.setItem('chamados.sessao', JSON.stringify(respostaLogin(USUARIO_DEV)));
    const dados = { ...chamado(10), tipo, periodicidade: tipo === 'ROTINA' ? 'Semanal · seg' : null, posicao: tipo === 'ROTINA' ? null : 1 };
    const detalhe: RotinaDetalhe = {
      cartao: rotinaCard(10, { situacao: 'VENCE_HOJE', diasParaPrazo: 0 }),
      projeto: { id: 1, nome: 'Projeto' },
      configuracao: { periodicidade: 'SEMANAL', diasDaSemana: ['MONDAY'], dataInicio: '2026-12-01', diasAvisoAntecedencia: 2 },
      frase: 'Toda segunda, a partir de 01/12/2026',
      pausadaEm: null,
      encerrada: false,
      proximas: ['2026-12-14', '2026-12-21'],
      versao: 0,
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ChamadoService, useValue: { buscar: vi.fn(() => of(dados)) } },
        { provide: RotinaService, useValue: { buscar: () => of(detalhe), ocorrencias: () => of(pagina([])) } },
        { provide: ProjetoService, useValue: { buscar: () => of({ id: 1, nome: 'Projeto', arquivado: false }) } },
        { provide: UsuarioService, useValue: { listarAtivos: () => of([]) } },
        { provide: FeedService, useValue: new Proxy({}, { get: () => () => of(pagina([])) }) },
      ],
    });
    const fixture = TestBed.createComponent(DetalheChamado);
    fixture.componentRef.setInput('id', '10');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('rotina mostra a seção da rotina e não deixa mudar o status à mão', async () => {
    const elemento = await montar('ROTINA');
    expect(elemento.querySelector('app-secao-rotina')).not.toBeNull();
    expect(elemento.textContent).toContain('Toda segunda, a partir de 01/12/2026');
    expect(elemento.textContent).toContain('Vence hoje');
    expect(elemento.querySelector('#titulo-status')).toBeNull();
    expect(elemento.querySelector('.selos app-badge-rotina')!.textContent).toContain('Semanal · seg');
    expect(elemento.textContent).not.toContain('Converter em rotina');
  });

  it('chamado pontual aberto oferece converter em rotina', async () => {
    const elemento = await montar('PONTUAL');
    expect(elemento.querySelector('#titulo-status')).not.toBeNull();
    expect(elemento.textContent).toContain('Converter em rotina');
    expect(elemento.querySelector('app-secao-rotina')).toBeNull();
  });
});
