package br.com.joveretec.chamados.comum.tempo;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Data e hora atuais. Todo cálculo de calendário (rotinas e prazos) usa o fuso de Brasília,
 * qualquer que seja o fuso do servidor. Os testes trocam este bean para fixar o "hoje".
 */
@ApplicationScoped
public class Relogio {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    public LocalDate hoje() {
        return LocalDate.now(FUSO);
    }

    public Instant agora() {
        return Instant.now();
    }
}
