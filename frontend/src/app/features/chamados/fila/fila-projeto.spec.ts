import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ApiErro } from '../../../core/api/api-erro';
import { ChamadoService } from '../../../core/api/chamado.service';
import { ProjetoService } from '../../../core/api/projeto.service';
import { UsuarioService } from '../../../core/api/usuario.service';
import { NotificacaoService } from '../../../core/notificacao/notificacao.service';
import { RotinaService } from '../../../core/api/rotina.service';
import { RotinasDoProjeto } from '../../../core/models/rotina';
import { chamado, chamadoResumo, ocorrencia, pagina, rotinaCard } from '../../../testes/dados';
import { simularDialogoModal } from '../../../testes/dialogo';
import { FilaProjeto } from './fila-projeto';

describe('FilaProjeto', () => {
  let fixture: ComponentFixture<FilaProjeto>;
  let chamados: { listar: ReturnType<typeof vi.fn>; reordenar: ReturnType<typeof vi.fn> };
  let rotinas: { listar: ReturnType<typeof vi.fn>; concluir: ReturnType<typeof vi.fn>; reabrir: ReturnType<typeof vi.fn> };
  let dadosRotinas: RotinasDoProjeto;
  const fila = [chamadoResumo(1, 1, 'Primeiro'), chamadoResumo(2, 2, 'Segundo'), chamadoResumo(3, 3, 'Terceiro')];

  beforeAll(simularDialogoModal);
  beforeEach(() => {
    dadosRotinas = { itens: [], total: 0, comPendencia: 0 };
  });

  async function montar(filtros: Record<string, string> = {}): Promise<HTMLElement> {
    chamados = {
      listar: vi.fn(() => of(pagina(fila))),
      reordenar: vi.fn(() => of(chamado())),
    };
    rotinas = {
      listar: vi.fn(() => of(dadosRotinas)),
      concluir: vi.fn(() => of(rotinaCard(1, { situacao: 'EM_DIA' }))),
      reabrir: vi.fn(() => of(rotinaCard(1))),
    };
    TestBed.configureTestingModule({
      imports: [FilaProjeto],
      providers: [
        provideRouter([]),
        { provide: ChamadoService, useValue: chamados },
        { provide: RotinaService, useValue: rotinas },
        { provide: ProjetoService, useValue: { listarParaSelecao: () => of([]) } },
        { provide: UsuarioService, useValue: { listarAtivos: () => of([]) } },
      ],
    });
    fixture = TestBed.createComponent(FilaProjeto);
    fixture.componentRef.setInput('projetoId', '1');
    for (const [nome, valor] of Object.entries(filtros)) {
      fixture.componentRef.setInput(nome, valor);
    }
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  function titulos(elemento: HTMLElement): string[] {
    return Array.from(elemento.querySelectorAll('.conteudo a')).map((a) => a.textContent!.trim());
  }

  it('lista só os chamados ativos do projeto, em ordem de posição', async () => {
    const elemento = await montar();
    expect(chamados.listar).toHaveBeenCalledWith(
      expect.objectContaining({ projetoId: 1, status: ['ABERTO', 'EM_ANDAMENTO'], ordem: 'POSICAO' }),
      { tamanho: 100 },
    );
    expect(titulos(elemento)).toEqual(['Primeiro', 'Segundo', 'Terceiro']);
    expect(elemento.textContent).not.toContain('reordenação fica desligada');
  });

  it('oferece só os chips de status Aberto e Em andamento', async () => {
    const elemento = await montar();
    const chips = Array.from(elemento.querySelectorAll('[aria-labelledby="rotulo-status"] .chip'));
    expect(chips.map((c) => c.textContent!.trim())).toEqual(['Aberto', 'Em andamento']);
  });

  it('aplica os filtros da URL e desliga a reordenação com aviso', async () => {
    const elemento = await montar({ urgencia: 'CRITICA', status: 'EM_ANDAMENTO', busca: 'login' });
    expect(chamados.listar).toHaveBeenCalledWith(
      expect.objectContaining({ projetoId: 1, urgencia: ['CRITICA'], status: ['EM_ANDAMENTO'], busca: 'login' }),
      { tamanho: 100 },
    );
    expect(elemento.textContent).toContain('reordenação fica desligada');
    const setas = Array.from(elemento.querySelectorAll('.setas button')) as HTMLButtonElement[];
    expect(setas.every((b) => b.disabled)).toBe(true);

    (elemento.querySelector('[aria-label="Descer Primeiro"]') as HTMLButtonElement).click();
    expect(chamados.reordenar).not.toHaveBeenCalled();
  });

  it('"Limpar filtros" mantém o projeto escolhido', async () => {
    const elemento = await montar({ urgencia: 'ALTA' });
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    (elemento.querySelector('.limpar') as HTMLButtonElement).click();
    expect(navegar).toHaveBeenCalledWith([], { queryParams: { projetoId: '1', aba: null } });
  });

  it('"descer" move o chamado e envia a nova posição (1-based)', async () => {
    const elemento = await montar();
    const descerPrimeiro = elemento.querySelector('[aria-label="Descer Primeiro"]') as HTMLButtonElement;
    descerPrimeiro.click();
    await fixture.whenStable();

    expect(chamados.reordenar).toHaveBeenCalledWith(1, 2);
    expect(chamados.listar).toHaveBeenCalledTimes(2);
  });

  it('desabilita subir no primeiro e descer no último', async () => {
    const elemento = await montar();
    expect((elemento.querySelector('[aria-label="Subir Primeiro"]') as HTMLButtonElement).disabled).toBe(true);
    expect((elemento.querySelector('[aria-label="Descer Terceiro"]') as HTMLButtonElement).disabled).toBe(true);
  });

  it('avisa e recarrega a fila se a reordenação falhar', async () => {
    const elemento = await montar();
    const erro = vi.spyOn(TestBed.inject(NotificacaoService), 'erro');
    chamados.reordenar.mockReturnValue(throwError(() => new ApiErro(422, 'REGRA_NEGOCIO', 'Projeto arquivado.')));

    (elemento.querySelector('[aria-label="Subir Terceiro"]') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(erro).toHaveBeenCalled();
    expect(chamados.listar).toHaveBeenCalledTimes(2);
    expect(titulos(elemento)).toEqual(['Primeiro', 'Segundo', 'Terceiro']);
  });

  it('a fila de chamados pede só os pontuais', async () => {
    await montar();
    expect(chamados.listar).toHaveBeenCalledWith(expect.objectContaining({ tipo: 'PONTUAL', ordem: 'POSICAO' }), { tamanho: 100 });
  });

  it('as abas mostram contadores e as pendências com ícone e texto', async () => {
    dadosRotinas = { itens: [rotinaCard(1)], total: 4, comPendencia: 2 };
    const elemento = await montar();
    const abaRotinas = elemento.querySelector('#aba-rotinas')!;
    expect(abaRotinas.textContent).toContain('↻');
    expect(abaRotinas.textContent).toContain('4');
    expect(abaRotinas.textContent).toContain('2 com pendência');
    expect(elemento.querySelector('#aba-chamados')!.getAttribute('aria-selected')).toBe('true');
  });

  it('trocar de aba vai para ?aba=rotinas', async () => {
    const elemento = await montar();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    (elemento.querySelector('#aba-rotinas') as HTMLButtonElement).click();
    expect(navegar).toHaveBeenCalledWith([], { queryParams: { aba: 'rotinas' }, queryParamsHandling: 'merge' });
  });

  it('a aba Rotinas agrupa por situação, sem alças de arrastar', async () => {
    dadosRotinas = {
      itens: [
        rotinaCard(1, { titulo: 'Backup', situacao: 'ATRASADA', diasParaPrazo: -2 }),
        rotinaCard(2, { titulo: 'Relatório', situacao: 'VENCE_HOJE', diasParaPrazo: 0 }),
        rotinaCard(3, { titulo: 'Conferência', situacao: 'PAUSADA' }),
      ],
      total: 3,
      comPendencia: 1,
    };
    const elemento = await montar({ aba: 'rotinas' });
    const grupos = Array.from(elemento.querySelectorAll('app-aba-rotinas h2')).map((h) => h.textContent!.replace(/\s+/g, ' ').trim());
    expect(grupos).toEqual(['Atrasadas (1)', 'Vencem hoje (1)', '▸ Pausadas (1)']);
    expect(elemento.textContent).toContain('Atrasada há 2 dias');
    expect(elemento.textContent).not.toContain('Conferência');
    expect(elemento.querySelector('.alca')).toBeNull();
  });

  it('marcar como feita abre o diálogo, conclui e oferece Desfazer', async () => {
    dadosRotinas = { itens: [rotinaCard(1, { titulo: 'Backup', ocorrenciaAtual: ocorrencia(55, '2026-12-10') })], total: 1, comPendencia: 0 };
    const elemento = await montar({ aba: 'rotinas' });
    const notificacao = TestBed.inject(NotificacaoService);
    const botao = Array.from(elemento.querySelectorAll('button')).find((b) => b.textContent!.includes('Marcar como feita'))!;
    botao.click();
    await fixture.whenStable();

    const formulario = elemento.querySelector('dialog form') as HTMLFormElement;
    formulario.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(rotinas.concluir).toHaveBeenCalledWith(55, expect.objectContaining({ observacao: null, linkEvidencia: null }));
    const aviso = notificacao.itens().at(-1)!;
    expect(aviso.mensagem).toBe('Rotina marcada como feita.');
    expect(aviso.acao?.rotulo).toBe('Desfazer');

    notificacao.executarAcao(aviso.id);
    expect(rotinas.reabrir).toHaveBeenCalledWith(55);
  });

  it('pular exige justificativa', async () => {
    dadosRotinas = { itens: [rotinaCard(1, { ocorrenciaAtual: ocorrencia(55, '2026-12-10') })], total: 1, comPendencia: 0 };
    const elemento = await montar({ aba: 'rotinas' });
    Array.from(elemento.querySelectorAll('button'))
      .find((b) => b.textContent!.includes('Pular período'))!
      .click();
    await fixture.whenStable();
    (elemento.querySelector('dialog form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    expect(elemento.querySelector('dialog')!.textContent).toContain('Campo obrigatório.');
  });
});
