import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { RotinaCard } from '../../core/models/rotina';
import { BadgeUrgencia } from '../../shared/componentes/badges';
import { BadgeRotina } from '../../shared/componentes/badge-rotina';
import { Responsaveis } from '../../shared/componentes/responsaveis';
import { ROTULO_SITUACAO } from '../../shared/rotulos';
import { ICONE_SITUACAO, SIMBOLO_TRILHA, avisosDoCard, descricaoTrilha, diaMes, textoSituacao } from './textos';

/** Card de uma rotina na aba Rotinas da fila. */
@Component({
  selector: 'app-card-rotina',
  imports: [RouterLink, BadgeUrgencia, BadgeRotina, Responsaveis],
  templateUrl: './card-rotina.html',
  styleUrl: './card-rotina.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CardRotina {
  readonly card = input.required<RotinaCard>();
  /** Falso em projeto arquivado (só leitura). */
  readonly podeAgir = input(true);

  readonly marcar = output<RotinaCard>();
  readonly pular = output<RotinaCard>();

  protected readonly SIMBOLO_TRILHA = SIMBOLO_TRILHA;
  protected readonly descricaoTrilha = descricaoTrilha;
  protected readonly diaMes = diaMes;

  protected readonly situacao = computed(() => textoSituacao(this.card()));
  protected readonly icone = computed(() => ICONE_SITUACAO[this.card().situacao]);
  protected readonly rotuloSituacao = computed(() => ROTULO_SITUACAO[this.card().situacao]);
  protected readonly avisos = computed(() => avisosDoCard(this.card()));
  /** Há um período em aberto para marcar (o vencido ou o atual)? */
  protected readonly acionavel = computed(() => {
    const c = this.card();
    return this.podeAgir() && c.situacao !== 'PAUSADA' && c.ocorrenciaAtual?.status === 'PENDENTE';
  });
  protected readonly classeEstado = computed(() => {
    switch (this.card().situacao) {
      case 'ATRASADA':
      case 'NAO_REALIZADA':
        return 'estado-atrasada';
      case 'VENCE_HOJE':
      case 'PROXIMA':
        return 'estado-alerta';
      case 'EM_DIA':
        return 'estado-em-dia';
      case 'PAUSADA':
        return 'estado-neutro';
    }
  });
}
