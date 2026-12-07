package br.com.joveretec.chamados.notificacao.control;

import br.com.joveretec.chamados.comum.erro.ExcecaoDeNegocio;
import br.com.joveretec.chamados.comum.tempo.Relogio;
import br.com.joveretec.chamados.notificacao.entity.Notificacao;
import br.com.joveretec.chamados.notificacao.entity.NotificacaoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
public class NotificacaoService {

    /** O sino mostra só as mais recentes. */
    public static final int LIMITE = 30;

    private final NotificacaoRepository notificacoes;
    private final Relogio relogio;

    public NotificacaoService(NotificacaoRepository notificacoes, Relogio relogio) {
        this.notificacoes = notificacoes;
        this.relogio = relogio;
    }

    public record Caixa(List<Notificacao> itens, long naoLidas) {
    }

    @Transactional
    public Caixa caixa(Long usuarioId) {
        return new Caixa(notificacoes.recentes(usuarioId, LIMITE), notificacoes.contarNaoLidas(usuarioId));
    }

    @Transactional
    public void marcarComoLida(Long id, Long usuarioId) {
        notificacoes.doUsuario(id, usuarioId)
                .orElseThrow(() -> ExcecaoDeNegocio.naoEncontrado("Notificação não encontrada."))
                .marcarComoLida(relogio.agora());
    }

    @Transactional
    public int marcarTodasComoLidas(Long usuarioId) {
        return notificacoes.marcarTodasComoLidas(usuarioId, relogio.agora());
    }
}
