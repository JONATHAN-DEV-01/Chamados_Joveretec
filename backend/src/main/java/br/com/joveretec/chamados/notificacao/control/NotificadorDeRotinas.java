package br.com.joveretec.chamados.notificacao.control;

import br.com.joveretec.chamados.notificacao.entity.NotificacaoRepository;
import br.com.joveretec.chamados.notificacao.entity.TipoNotificacao;
import br.com.joveretec.chamados.rotina.control.DescricaoDeRotinas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Gera os avisos do sino para os períodos pendentes das rotinas:
 * <ul>
 *   <li>PROXIMA: uma vez por período, quando o prazo entra na antecedência configurada;</li>
 *   <li>VENCE_HOJE: no dia do prazo;</li>
 *   <li>ATRASADA: no 1º, 3º, 5º… dia de atraso, enquanto o período continuar pendente.</li>
 * </ul>
 * Vão para os responsáveis ativos da rotina; sem nenhum, para os administradores ativos.
 * Idempotente: a chave única da tabela descarta o que já foi avisado.
 */
@ApplicationScoped
public class NotificadorDeRotinas {

    private static final Logger LOG = Logger.getLogger(NotificadorDeRotinas.class);

    private final NotificacaoRepository notificacoes;
    private final AvisoExterno avisoExterno;

    public NotificadorDeRotinas(NotificacaoRepository notificacoes, AvisoExterno avisoExterno) {
        this.notificacoes = notificacoes;
        this.avisoExterno = avisoExterno;
    }

    /** Aviso a gravar (antes de saber os destinatários). */
    record Aviso(TipoNotificacao tipo, long ocorrenciaId, long chamadoId, LocalDate dia, String titulo, String mensagem) {
    }

    /** Retorna quantos avisos novos foram gravados (0 se outra verificação já está gerando). */
    @Transactional
    public int notificar(LocalDate hoje) {
        if (!notificacoes.tentarTravar()) {
            LOG.info("Avisos das rotinas já estão sendo gerados por outra verificação; esta foi ignorada.");
            return 0;
        }
        List<Aviso> avisos = new ArrayList<>();
        for (Object[] linha : notificacoes.candidatos(hoje)) {
            avisoPara(linha, hoje).ifPresent(avisos::add);
        }
        if (avisos.isEmpty()) {
            return 0;
        }
        Map<Long, Set<Long>> responsaveis = new HashMap<>();
        for (Object[] par : notificacoes.responsaveisAtivos(avisos.stream().map(Aviso::chamadoId).distinct().toList())) {
            responsaveis.computeIfAbsent(numero(par[0]), k -> new LinkedHashSet<>()).add(numero(par[1]));
        }
        List<Long> admins = null;
        int criados = 0;
        for (Aviso aviso : avisos) {
            Set<Long> destino = responsaveis.get(aviso.chamadoId());
            if (destino == null || destino.isEmpty()) {
                admins = admins != null ? admins : notificacoes.adminsAtivos();
                destino = new LinkedHashSet<>(admins);
            }
            for (Long usuarioId : destino) {
                if (notificacoes.inserirSeNaoExistir(usuarioId, aviso.tipo(), aviso.ocorrenciaId(), aviso.chamadoId(),
                        aviso.dia(), aviso.titulo(), aviso.mensagem())) {
                    criados++;
                    avisoExterno.avisar(usuarioId, aviso.tipo(), aviso.chamadoId(), aviso.titulo(), aviso.mensagem());
                }
            }
        }
        if (criados > 0) {
            LOG.infof("%d aviso(s) de rotina criado(s) em %s.", criados, hoje);
        }
        return criados;
    }

    private static Optional<Aviso> avisoPara(Object[] linha, LocalDate hoje) {
        long ocorrenciaId = numero(linha[0]);
        LocalDate prazo = data(linha[1]);
        long chamadoId = numero(linha[2]);
        String titulo = (String) linha[3];
        int antecedencia = ((Number) linha[4]).intValue();
        long dias = ChronoUnit.DAYS.between(hoje, prazo);
        String data = DescricaoDeRotinas.data(prazo);
        if (dias == 0) {
            return Optional.of(new Aviso(TipoNotificacao.VENCE_HOJE, ocorrenciaId, chamadoId, hoje, titulo,
                    "Vence hoje (" + data + ")."));
        }
        if (dias > 0) {
            if (dias > antecedencia) {
                return Optional.empty();
            }
            String quando = dias == 1 ? "amanhã" : "em " + dias + " dias";
            // O prazo como "dia": um aviso por período, mesmo que a antecedência seja de vários dias.
            return Optional.of(new Aviso(TipoNotificacao.PROXIMA, ocorrenciaId, chamadoId, prazo, titulo,
                    "Vence " + quando + " (" + data + ")."));
        }
        long atraso = -dias;
        if (atraso % 2 == 0) {
            return Optional.empty();
        }
        String ha = atraso == 1 ? "1 dia" : atraso + " dias";
        return Optional.of(new Aviso(TipoNotificacao.ATRASADA, ocorrenciaId, chamadoId, hoje, titulo,
                "Atrasada há " + ha + " (prazo " + data + ")."));
    }

    private static long numero(Object valor) {
        return ((Number) valor).longValue();
    }

    private static LocalDate data(Object valor) {
        return valor instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) valor;
    }
}
