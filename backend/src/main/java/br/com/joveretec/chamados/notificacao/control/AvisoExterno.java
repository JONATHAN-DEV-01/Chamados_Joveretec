package br.com.joveretec.chamados.notificacao.control;

import br.com.joveretec.chamados.notificacao.entity.TipoNotificacao;

/**
 * Ponto de extensão para avisar fora da plataforma (e-mail, por exemplo) quando um aviso novo é
 * criado. Ainda não há infraestrutura de e-mail: a implementação padrão não envia nada
 * ({@link SemAvisoExterno}). Para ligar o e-mail, crie outra implementação com
 * {@code @Alternative @Priority} e configure o provedor (ver PENDENCIAS.md).
 */
public interface AvisoExterno {

    void avisar(Long usuarioId, TipoNotificacao tipo, Long chamadoId, String titulo, String mensagem);
}
