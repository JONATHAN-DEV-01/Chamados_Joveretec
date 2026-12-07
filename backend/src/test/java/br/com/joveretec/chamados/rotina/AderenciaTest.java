package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.rotina.control.Aderencia;
import br.com.joveretec.chamados.rotina.control.Aderencia.Item;
import br.com.joveretec.chamados.rotina.entity.StatusOcorrencia;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static br.com.joveretec.chamados.rotina.entity.StatusOcorrencia.CONCLUIDA;
import static br.com.joveretec.chamados.rotina.entity.StatusOcorrencia.CONCLUIDA_COM_ATRASO;
import static br.com.joveretec.chamados.rotina.entity.StatusOcorrencia.NAO_APLICAVEL;
import static br.com.joveretec.chamados.rotina.entity.StatusOcorrencia.NAO_REALIZADA;
import static br.com.joveretec.chamados.rotina.entity.StatusOcorrencia.PENDENTE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AderenciaTest {

    private static final LocalDate HOJE = LocalDate.parse("2026-12-07");

    /** Ocorrências diárias terminando em {@code HOJE + diasAteOPrimeiro}, mais recente primeiro. */
    private static List<Item> itens(int diasAteOPrimeiro, StatusOcorrencia... maisRecentesPrimeiro) {
        List<Item> itens = new ArrayList<>();
        for (int i = 0; i < maisRecentesPrimeiro.length; i++) {
            itens.add(new Item(HOJE.plusDays(diasAteOPrimeiro - i), maisRecentesPrimeiro[i]));
        }
        return itens;
    }

    @Test
    void periodoAtualNoPrazoFicaForaEAtrasadaContaComoFalha() {
        Aderencia a = Aderencia.calcular(itens(0, PENDENTE, PENDENTE, CONCLUIDA), HOJE);
        // PENDENTE de hoje fica de fora; a de ontem venceu (falha).
        assertEquals(List.of(CONCLUIDA, PENDENTE), a.trilha());
        assertEquals(50, a.percentual());
    }

    @Test
    void naoRealizadaEFalhaPuladaNaoConta() {
        Aderencia a = Aderencia.calcular(itens(-1, CONCLUIDA_COM_ATRASO, NAO_APLICAVEL, NAO_REALIZADA, CONCLUIDA), HOJE);
        assertEquals(List.of(CONCLUIDA, NAO_REALIZADA, NAO_APLICAVEL, CONCLUIDA_COM_ATRASO), a.trilha());
        assertEquals(67, a.percentual());
    }

    @Test
    void limitaAosOitoUltimosPeriodos() {
        StatusOcorrencia[] dez = new StatusOcorrencia[10];
        java.util.Arrays.fill(dez, CONCLUIDA);
        dez[8] = NAO_REALIZADA;
        dez[9] = NAO_REALIZADA; // os dois mais antigos ficam fora
        Aderencia a = Aderencia.calcular(itens(-1, dez), HOJE);
        assertEquals(8, a.trilha().size());
        assertEquals(100, a.percentual());
    }

    @Test
    void semPeriodoAvaliavel() {
        assertNull(Aderencia.calcular(itens(3, PENDENTE), HOJE).percentual());
        assertNull(Aderencia.calcular(itens(-1, NAO_APLICAVEL), HOJE).percentual());
        assertEquals(List.of(), Aderencia.calcular(List.of(), HOJE).trilha());
    }
}
