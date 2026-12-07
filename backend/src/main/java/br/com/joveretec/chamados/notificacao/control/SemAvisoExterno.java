package br.com.joveretec.chamados.notificacao.control;

import br.com.joveretec.chamados.notificacao.entity.TipoNotificacao;
import jakarta.enterprise.context.ApplicationScoped;

/** Padrão enquanto não há e-mail: os avisos ficam só no sino. */
@ApplicationScoped
public class SemAvisoExterno implements AvisoExterno {

    @Override
    public void avisar(Long usuarioId, TipoNotificacao tipo, Long chamadoId, String titulo, String mensagem) {
        // Nada a fazer: sem canal externo configurado.
    }
}
