import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RotinasDoProjeto } from '../../core/models/rotina';
import { rotinaCard } from '../../testes/dados';
import { MinhasRotinas } from './minhas-rotinas';

describe('MinhasRotinas', () => {
  async function montar(dados: RotinasDoProjeto) {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(MinhasRotinas);
    fixture.componentRef.setInput('dados', dados);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('lista as rotinas com ícone e texto da situação, link para o chamado e o contador de pendências', async () => {
    const elemento = await montar({
      itens: [
        rotinaCard(1, { titulo: 'Backup', situacao: 'ATRASADA', diasParaPrazo: -2 }),
        rotinaCard(2, { titulo: 'Relatório', situacao: 'VENCE_HOJE', diasParaPrazo: 0 }),
      ],
      total: 2,
      comPendencia: 1,
    });
    const itens = Array.from(elemento.querySelectorAll('li'));
    expect(itens).toHaveLength(2);
    expect(itens[0].textContent).toContain('⚠');
    expect(itens[0].textContent).toContain('Atrasada há 2 dias');
    expect(itens[0].textContent).toContain('↻');
    expect(itens[0].querySelector('a')!.getAttribute('href')).toBe('/chamados/1');
    expect(itens[1].textContent).toContain('Vence hoje');
    expect(elemento.querySelector('.pendencias')!.textContent).toContain('1 com pendência');
  });

  it('mostra no máximo 5 e avisa quantas faltam', async () => {
    const itens = Array.from({ length: 7 }, (_, i) => rotinaCard(i + 1));
    const elemento = await montar({ itens, total: 7, comPendencia: 0 });
    expect(elemento.querySelectorAll('li')).toHaveLength(5);
    expect(elemento.textContent).toContain('e mais 2');
    expect(elemento.querySelector('.pendencias')).toBeNull();
  });

  it('sem rotinas, mostra a mensagem de vazio', async () => {
    const elemento = await montar({ itens: [], total: 0, comPendencia: 0 });
    expect(elemento.textContent).toContain('Nenhuma rotina com você como responsável.');
  });
});
