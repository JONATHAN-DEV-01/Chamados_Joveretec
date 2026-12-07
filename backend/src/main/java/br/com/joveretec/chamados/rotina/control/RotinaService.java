package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.chamado.control.HistoricoService;
import br.com.joveretec.chamados.chamado.control.RegrasDeAutoria;
import br.com.joveretec.chamados.chamado.entity.CampoHistorico;
import br.com.joveretec.chamados.chamado.entity.Chamado;
import br.com.joveretec.chamados.chamado.entity.ChamadoRepository;
import br.com.joveretec.chamados.chamado.entity.StatusChamado;
import br.com.joveretec.chamados.comum.erro.ExcecaoDeNegocio;
import br.com.joveretec.chamados.comum.paginacao.Pagina;
import br.com.joveretec.chamados.comum.paginacao.Paginacao;
import br.com.joveretec.chamados.comum.tempo.Relogio;
import br.com.joveretec.chamados.projeto.control.ProjetoService;
import br.com.joveretec.chamados.rotina.entity.ConfiguracaoRotina;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.Rotina;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrencia;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrenciaRepository;
import br.com.joveretec.chamados.rotina.entity.RotinaRepository;
import br.com.joveretec.chamados.rotina.entity.StatusOcorrencia;
import br.com.joveretec.chamados.usuario.control.UsuarioService;
import br.com.joveretec.chamados.usuario.entity.Usuario;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Regras das rotinas. Quem pode editar chamados pode criar, editar, pausar, encerrar, concluir e
 * pular; desfazer uma conclusão (ou um pulo) é só de quem a fez ou de um administrador. Projeto
 * arquivado bloqueia todas as alterações.
 */
@ApplicationScoped
public class RotinaService {

    private static final Logger LOG = Logger.getLogger(RotinaService.class);

    static final String PROJETO_ARQUIVADO = "O projeto está arquivado e não aceita alterações em rotinas.";
    static final int MAXIMO_LINK = 1000;

    private final RotinaRepository rotinas;
    private final RotinaOcorrenciaRepository ocorrencias;
    private final GeradorDeOcorrencias gerador;
    private final HistoricoService historico;
    private final ChamadoRepository chamados;
    private final ProjetoService projetos;
    private final UsuarioService usuarios;
    private final Relogio relogio;

    public RotinaService(RotinaRepository rotinas, RotinaOcorrenciaRepository ocorrencias,
                         GeradorDeOcorrencias gerador, HistoricoService historico, ChamadoRepository chamados,
                         ProjetoService projetos, UsuarioService usuarios, Relogio relogio) {
        this.rotinas = rotinas;
        this.ocorrencias = ocorrencias;
        this.gerador = gerador;
        this.historico = historico;
        this.chamados = chamados;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    /** Rotina com tudo o que as telas mostram, já calculado (sem carga preguiçosa depois da transação). */
    public record VisaoRotina(Rotina rotina, Chamado chamado, List<Usuario> responsaveis, CartaoDeRotina cartao) {
    }

    /** Detalhe: visão + próximas datas previstas (vazio se pausada ou encerrada). */
    public record DetalheRotina(VisaoRotina visao, List<LocalDate> proximas, boolean encerrada) {
    }

    public record Previsao(boolean valida, List<String> erros, String rotulo, String frase, List<LocalDate> proximas) {
    }

    /** Filtros da aba Rotinas (todos opcionais). */
    public record FiltroRotinas(String busca, Long responsavelId, boolean semResponsavel,
                                Set<Periodicidade> periodicidades,
                                Set<SituacaoRotina> situacoes) {
    }

    /** {@code total} e {@code comPendencia} (atrasadas + não realizadas) contam todas, sem os filtros. */
    public record RotinasDoProjeto(List<VisaoRotina> itens, int total, int comPendencia) {
    }

    // ---------------------------------------------------------------- criação

    /**
     * Cria a configuração de um chamado que acabou de virar rotina (criação ou conversão) e gera
     * o período atual. Quem chama já garantiu o projeto ativo e tirou o chamado da fila.
     */
    @Transactional
    public Rotina criarPara(Chamado chamado, ConfiguracaoRotina configuracao, Usuario autor, CampoHistorico registro) {
        LocalDate hoje = relogio.hoje();
        validar(configuracao, null, hoje);
        Rotina rotina = new Rotina(chamado, configuracao, hoje);
        rotinas.persist(rotina);
        historico.registrar(chamado, autor, registro, null, DescricaoDeRotinas.frase(configuracao));
        gerador.sincronizar(rotina, hoje);
        LOG.infof("Rotina id=%d criada (%s) pelo usuário id=%d.", chamado.getId(), registro, autor.getId());
        return rotina;
    }

    public Previsao prever(ConfiguracaoRotina configuracao) {
        RegraDeRecorrencia regra = RegraDeRecorrencia.de(configuracao);
        List<String> erros = new ArrayList<>(regra.erros());
        if (configuracao.diasAvisoAntecedencia() < 0 || configuracao.diasAvisoAntecedencia() > 60) {
            erros.add("A antecedência do aviso deve ficar entre 0 e 60 dias.");
        }
        if (!erros.isEmpty()) {
            return new Previsao(false, erros, null, null, List.of());
        }
        LocalDate hoje = relogio.hoje();
        LocalDate de = configuracao.dataInicio().isAfter(hoje) ? configuracao.dataInicio() : hoje;
        return new Previsao(true, List.of(), DescricaoDeRotinas.rotulo(configuracao),
                DescricaoDeRotinas.frase(configuracao), regra.proximos(de, 3));
    }

    // ---------------------------------------------------------------- consulta

    /** Rotinas vigentes do projeto (ativas e pausadas), com as ocorrências geradas até hoje. */
    @Transactional
    public RotinasDoProjeto listarDoProjeto(Long projetoId, FiltroRotinas filtro) {
        projetos.buscar(projetoId);
        LocalDate hoje = relogio.hoje();
        List<Rotina> doProjeto = rotinas.listarVigentesDoProjeto(projetoId).stream()
                .filter(r -> !atualizar(r, hoje).encerrada())
                .toList();
        List<VisaoRotina> todas = visoes(doProjeto, hoje);
        int comPendencia = (int) todas.stream().filter(v -> v.cartao().situacao() == SituacaoRotina.ATRASADA
                || v.cartao().situacao() == SituacaoRotina.NAO_REALIZADA).count();
        List<VisaoRotina> filtradas = todas.stream()
                .filter(v -> atende(v, filtro))
                .sorted(Comparator
                        .comparing((VisaoRotina v) -> v.cartao().situacao())
                        .thenComparing(v -> v.cartao().diasParaPrazo(),
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(v -> v.chamado().getTitulo(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new RotinasDoProjeto(filtradas, todas.size(), comPendencia);
    }

    /** Card "Minhas rotinas" do Dashboard: as rotinas em que o usuário é responsável, as mais urgentes primeiro. */
    @Transactional
    public RotinasDoProjeto listarDoResponsavel(Long usuarioId, Long projetoId) {
        LocalDate hoje = relogio.hoje();
        List<Rotina> minhas = rotinas.listarVigentesDoResponsavel(usuarioId, projetoId).stream()
                .filter(r -> !atualizar(r, hoje).encerrada())
                .toList();
        List<VisaoRotina> todas = visoes(minhas, hoje).stream()
                .sorted(Comparator
                        .comparing((VisaoRotina v) -> v.cartao().situacao())
                        .thenComparing(v -> v.cartao().diasParaPrazo(),
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(v -> v.chamado().getTitulo(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        int comPendencia = (int) todas.stream().filter(v -> v.cartao().situacao() == SituacaoRotina.ATRASADA
                || v.cartao().situacao() == SituacaoRotina.NAO_REALIZADA).count();
        return new RotinasDoProjeto(todas, todas.size(), comPendencia);
    }

    @Transactional
    public DetalheRotina detalhar(Long id) {
        Rotina rotina = buscar(id);
        LocalDate hoje = relogio.hoje();
        atualizar(rotina, hoje);
        VisaoRotina visao = visoes(List.of(rotina), hoje).getFirst();
        boolean encerrada = rotina.getChamado().getStatus() == StatusChamado.CONCLUIDO;
        return new DetalheRotina(visao, encerrada || !rotina.isAtiva() ? List.of() : proximas(rotina, hoje), encerrada);
    }

    @Transactional
    public Pagina<RotinaOcorrencia> ocorrencias(Long id, Paginacao paginacao) {
        atualizar(buscar(id), relogio.hoje());
        return Pagina.de(ocorrencias.pagina(id, paginacao.pagina(), paginacao.tamanho()),
                ocorrencias.count("rotina.id", id), paginacao);
    }

    public Rotina buscar(Long id) {
        return rotinas.buscarCompleta(id)
                .orElseThrow(() -> ExcecaoDeNegocio.naoEncontrado("Rotina não encontrada."));
    }

    // ---------------------------------------------------------------- configuração

    @Transactional
    public Rotina editar(Long id, ConfiguracaoRotina nova, long versao, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        Rotina rotina = buscarParaAlteracao(id);
        if (rotina.getVersao() != versao) {
            throw ExcecaoDeNegocio.conflito("A rotina foi alterada por outra pessoa. Recarregue e tente novamente.");
        }
        LocalDate hoje = relogio.hoje();
        ConfiguracaoRotina atual = rotina.configuracao();
        validar(nova, atual, hoje);

        String fraseAntes = DescricaoDeRotinas.frase(atual);
        String fraseDepois = DescricaoDeRotinas.frase(nova);
        if (!fraseAntes.equals(fraseDepois)) {
            historico.registrar(rotina.getChamado(), autor, CampoHistorico.ROTINA_PERIODICIDADE, fraseAntes, fraseDepois);
            rotina.reconfigurar(nova, hoje);
            gerador.recalcularPendentesFuturas(rotina, hoje);
        } else {
            rotina.reconfigurar(nova, rotina.getGerarAPartirDe());
        }
        if (atual.diasAvisoAntecedencia() != nova.diasAvisoAntecedencia()) {
            historico.registrar(rotina.getChamado(), autor, CampoHistorico.ROTINA_ANTECEDENCIA,
                    dias(atual.diasAvisoAntecedencia()), dias(nova.diasAvisoAntecedencia()));
        }
        return rotina;
    }

    /** Pausada não gera períodos nem avisos; a pendente que ainda não venceu sai. */
    @Transactional
    public Rotina pausar(Long id, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        Rotina rotina = buscarParaAlteracao(id);
        if (!rotina.isAtiva()) {
            throw ExcecaoDeNegocio.conflito("A rotina já está pausada.");
        }
        rotina.pausar(relogio.agora());
        ocorrencias.removerPendentesAPartirDe(id, relogio.hoje());
        historico.registrar(rotina.getChamado(), autor, CampoHistorico.ROTINA_PAUSADA, null, null);
        return rotina;
    }

    /** Retoma a partir de hoje; os períodos em que ficou pausada não contam. */
    @Transactional
    public Rotina retomar(Long id, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        Rotina rotina = buscarParaAlteracao(id);
        if (rotina.isAtiva()) {
            throw ExcecaoDeNegocio.conflito("A rotina não está pausada.");
        }
        LocalDate hoje = relogio.hoje();
        rotina.retomar(hoje);
        gerador.sincronizar(rotina, hoje);
        historico.registrar(rotina.getChamado(), autor, CampoHistorico.ROTINA_RETOMADA, null, null);
        return rotina;
    }

    /**
     * Encerra hoje: não gera mais períodos e o chamado fica Concluído (sai da aba). Os períodos
     * passados continuam no histórico.
     */
    @Transactional
    public Rotina encerrar(Long id, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        Rotina rotina = buscarParaAlteracao(id);
        LocalDate hoje = relogio.hoje();
        rotina.encerrarEm(hoje);
        ocorrencias.removerPendentesAPartirDe(id, hoje);
        Chamado chamado = rotina.getChamado();
        historico.registrarSeAlterado(chamado, autor, CampoHistorico.STATUS, chamado.getStatus(), StatusChamado.CONCLUIDO);
        chamado.alterarStatus(StatusChamado.CONCLUIDO);
        historico.registrar(chamado, autor, CampoHistorico.ROTINA_ENCERRADA, null, DescricaoDeRotinas.data(hoje));
        return rotina;
    }

    /**
     * Reativa uma rotina encerrada (só administradores, garantido no resource): volta a Aberto,
     * sem data de fim, e gera períodos só a partir de hoje.
     */
    @Transactional
    public Rotina reativar(Long id, Long adminId) {
        Usuario admin = usuarios.buscarAutor(adminId);
        Rotina rotina = buscar(id);
        Chamado chamado = rotina.getChamado();
        if (chamado.getProjeto().isArquivado()) {
            throw ExcecaoDeNegocio.regraDeNegocio(PROJETO_ARQUIVADO);
        }
        if (chamado.getStatus() != StatusChamado.CONCLUIDO) {
            throw ExcecaoDeNegocio.conflito("A rotina não está encerrada.");
        }
        LocalDate hoje = relogio.hoje();
        historico.registrarSeAlterado(chamado, admin, CampoHistorico.STATUS, chamado.getStatus(), StatusChamado.ABERTO);
        chamado.alterarStatus(StatusChamado.ABERTO);
        rotina.reativar(hoje);
        historico.registrar(chamado, admin, CampoHistorico.ROTINA_REATIVADA, null, DescricaoDeRotinas.data(hoje));
        gerador.sincronizar(rotina, hoje);
        return rotina;
    }

    // ---------------------------------------------------------------- verificação diária

    public record Atualizacao(int ocorrenciasCriadas, boolean encerrada) {
    }

    /** Gera os períodos até hoje e encerra a rotina se a data de fim chegou (job, cron e telas). */
    @Transactional
    public Atualizacao atualizar(Long id, LocalDate hoje) {
        return atualizar(rotinas.findById(id), hoje);
    }

    private Atualizacao atualizar(Rotina rotina, LocalDate hoje) {
        int criadas = gerador.sincronizar(rotina, hoje);
        return new Atualizacao(criadas, encerrarSeTerminou(rotina, hoje));
    }

    /**
     * Encerramento automático: a data de fim chegou e nenhum período está pendente (todos
     * concluídos, pulados ou não realizados). Registrado no histórico como ação do sistema.
     */
    private boolean encerrarSeTerminou(Rotina rotina, LocalDate hoje) {
        Chamado chamado = rotina.getChamado();
        if (chamado.getStatus() == StatusChamado.CONCLUIDO || !rotina.fimChegou(hoje)
                || ocorrencias.contarPendentes(rotina.getId()) > 0) {
            return false;
        }
        historico.registrarSeAlterado(chamado, null, CampoHistorico.STATUS, chamado.getStatus(), StatusChamado.CONCLUIDO);
        chamado.alterarStatus(StatusChamado.CONCLUIDO);
        historico.registrar(chamado, null, CampoHistorico.ROTINA_ENCERRADA_AUTO, null,
                "Data de fim: " + DescricaoDeRotinas.data(rotina.getDataFim()));
        LOG.infof("Rotina id=%d encerrada automaticamente (data de fim %s).", rotina.getId(), rotina.getDataFim());
        return true;
    }

    // ---------------------------------------------------------------- ocorrências

    /**
     * Marca o período como feito. A data de execução (padrão: hoje) pode ser retroativa, desde que
     * dentro do período; depois do prazo, fica "concluída com atraso".
     */
    @Transactional
    public Rotina concluir(Long ocorrenciaId, LocalDate dataExecucao, String observacao, String link, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        RotinaOcorrencia ocorrencia = buscarOcorrenciaParaAlteracao(ocorrenciaId);
        if (!ocorrencia.getStatus().emAberto()) {
            throw ExcecaoDeNegocio.conflito("Este período já foi concluído ou pulado. Recarregue a página.");
        }
        LocalDate hoje = relogio.hoje();
        LocalDate data = dataExecucao == null ? hoje : dataExecucao;
        if (data.isAfter(hoje)) {
            throw ExcecaoDeNegocio.validacao("A data de execução não pode ser no futuro.");
        }
        if (data.isBefore(ocorrencia.getPeriodoInicio())) {
            throw ExcecaoDeNegocio.validacao("A data de execução deve ser a partir do início do período ("
                    + DescricaoDeRotinas.data(ocorrencia.getPeriodoInicio()) + ").");
        }
        ocorrencia.concluir(autor, data, textoOuNulo(observacao), linkValidado(link), relogio.agora());
        registrarNaOcorrencia(ocorrencia, autor, CampoHistorico.OCORRENCIA_CONCLUIDA, null,
                "Prazo " + DescricaoDeRotinas.data(ocorrencia.getPrazo())
                        + (ocorrencia.getStatus() == StatusOcorrencia.CONCLUIDA_COM_ATRASO ? " (com atraso)" : ""));
        return ocorrencia.getRotina();
    }

    /** Pula o período (ex.: feriado), com justificativa obrigatória. Não conta na aderência. */
    @Transactional
    public Rotina pular(Long ocorrenciaId, String justificativa, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        RotinaOcorrencia ocorrencia = buscarOcorrenciaParaAlteracao(ocorrenciaId);
        if (!ocorrencia.getStatus().emAberto()) {
            throw ExcecaoDeNegocio.conflito("Este período já foi concluído ou pulado. Recarregue a página.");
        }
        String texto = textoOuNulo(justificativa);
        if (texto == null) {
            throw ExcecaoDeNegocio.validacao("Informe a justificativa para pular o período.");
        }
        ocorrencia.pular(autor, texto, relogio.agora());
        registrarNaOcorrencia(ocorrencia, autor, CampoHistorico.OCORRENCIA_PULADA, null,
                "Prazo " + DescricaoDeRotinas.data(ocorrencia.getPrazo()) + ": " + texto);
        return ocorrencia.getRotina();
    }

    /** Desfaz uma conclusão ou um pulo (inclusive o "Desfazer" do aviso): só quem fez ou um administrador. */
    @Transactional
    public Rotina reabrir(Long ocorrenciaId, Long autorId) {
        Usuario autor = usuarios.buscarAutor(autorId);
        RotinaOcorrencia ocorrencia = buscarOcorrenciaParaAlteracao(ocorrenciaId);
        if (ocorrencia.getStatus().emAberto()) {
            throw ExcecaoDeNegocio.conflito("Este período já está em aberto.");
        }
        RegrasDeAutoria.garantir(ocorrencia.getConcluidaPor(), autor,
                "Só quem concluiu ou pulou este período, ou um administrador, pode desfazer.");
        StatusOcorrencia antes = ocorrencia.getStatus();
        ocorrencia.reabrir(ocorrencias.prazoSeguintePassou(ocorrencia, relogio.hoje()));
        registrarNaOcorrencia(ocorrencia, autor, CampoHistorico.OCORRENCIA_REABERTA, antes.name(),
                "Prazo " + DescricaoDeRotinas.data(ocorrencia.getPrazo()));
        return ocorrencia.getRotina();
    }

    /** Visão atualizada de uma rotina (resposta das ações, para o card se atualizar). */
    @Transactional
    public VisaoRotina visao(Long id) {
        Rotina rotina = buscar(id);
        return visoes(List.of(rotina), relogio.hoje()).getFirst();
    }

    // ---------------------------------------------------------------- apoio

    private Rotina buscarParaAlteracao(Long id) {
        Rotina rotina = buscar(id);
        if (rotina.getChamado().getProjeto().isArquivado()) {
            throw ExcecaoDeNegocio.regraDeNegocio(PROJETO_ARQUIVADO);
        }
        if (rotina.getChamado().getStatus() == StatusChamado.CONCLUIDO) {
            throw ExcecaoDeNegocio.regraDeNegocio("A rotina está encerrada e não aceita alterações.");
        }
        return rotina;
    }

    private RotinaOcorrencia buscarOcorrenciaParaAlteracao(Long id) {
        RotinaOcorrencia ocorrencia = ocorrencias.buscarParaAcao(id)
                .orElseThrow(() -> ExcecaoDeNegocio.naoEncontrado("Período da rotina não encontrado."));
        if (ocorrencia.getRotina().getChamado().getProjeto().isArquivado()) {
            throw ExcecaoDeNegocio.regraDeNegocio(PROJETO_ARQUIVADO);
        }
        return ocorrencia;
    }

    private void registrarNaOcorrencia(RotinaOcorrencia ocorrencia, Usuario autor, CampoHistorico campo,
                                       String antes, String depois) {
        Chamado chamado = ocorrencia.getRotina().getChamado();
        historico.registrar(chamado, autor, campo, antes, depois);
        chamados.registrarAtividade(chamado.getId());
    }

    /** Valida a regra e as datas. Na edição, a data de fim só é conferida se mudou. */
    private static void validar(ConfiguracaoRotina nova, ConfiguracaoRotina atual, LocalDate hoje) {
        RegraDeRecorrencia.de(nova).validar();
        if (nova.diasAvisoAntecedencia() < 0 || nova.diasAvisoAntecedencia() > 60) {
            throw ExcecaoDeNegocio.validacao("A antecedência do aviso deve ficar entre 0 e 60 dias.");
        }
        boolean fimMudou = atual == null || !Objects.equals(atual.dataFim(), nova.dataFim());
        if (fimMudou && nova.dataFim() != null && nova.dataFim().isBefore(hoje)) {
            throw ExcecaoDeNegocio.validacao(
                    "A data de fim não pode ser anterior a hoje. Para parar a rotina agora, use \"Encerrar\".");
        }
    }

    private List<VisaoRotina> visoes(List<Rotina> lista, LocalDate hoje) {
        List<Long> ids = lista.stream().map(Rotina::getId).toList();
        Map<Long, List<RotinaOcorrencia>> recentes = ocorrencias.recentesPorRotina(ids, CartaoDeRotina.OCORRENCIAS_RECENTES);
        Map<Long, Long> naoRealizadas = ocorrencias.contarNaoRealizadas(ids);
        return lista.stream()
                .map(r -> new VisaoRotina(r, r.getChamado(), r.getChamado().getResponsaveis(),
                        CartaoDeRotina.calcular(r, recentes.getOrDefault(r.getId(), List.of()),
                                naoRealizadas.getOrDefault(r.getId(), 0L), hoje)))
                .toList();
    }

    /** Próximos 5 prazos a partir de hoje, sem os que já foram resolvidos (feitos ou pulados antes). */
    private List<LocalDate> proximas(Rotina rotina, LocalDate hoje) {
        LocalDate de = rotina.getGerarAPartirDe().isAfter(hoje) ? rotina.getGerarAPartirDe() : hoje;
        Set<LocalDate> resolvidas = ocorrencias.listarDaRotina(rotina.getId()).stream()
                .filter(o -> !o.getStatus().emAberto() && !o.getPrazo().isBefore(de))
                .map(RotinaOcorrencia::getPrazo)
                .collect(Collectors.toSet());
        return RegraDeRecorrencia.de(rotina.configuracao()).prazosAPartirDe(de)
                .filter(d -> !resolvidas.contains(d))
                .limit(5)
                .toList();
    }

    private static boolean atende(VisaoRotina v, FiltroRotinas f) {
        if (f == null) {
            return true;
        }
        if (f.busca() != null && !f.busca().isBlank()
                && !v.chamado().getTitulo().toLowerCase().contains(f.busca().trim().toLowerCase())) {
            return false;
        }
        if (f.responsavelId() != null && v.responsaveis().stream().noneMatch(u -> u.getId().equals(f.responsavelId()))) {
            return false;
        }
        if (f.semResponsavel() && !v.responsaveis().isEmpty()) {
            return false;
        }
        if (!f.periodicidades().isEmpty() && !f.periodicidades().contains(v.rotina().getPeriodicidade())) {
            return false;
        }
        return f.situacoes().isEmpty() || f.situacoes().contains(v.cartao().situacao());
    }

    private static String textoOuNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private static String linkValidado(String link) {
        String valor = textoOuNulo(link);
        if (valor == null) {
            return null;
        }
        String minusculo = valor.toLowerCase();
        if (!minusculo.startsWith("http://") && !minusculo.startsWith("https://")) {
            throw ExcecaoDeNegocio.validacao("O link de evidência deve começar com http:// ou https://.");
        }
        if (valor.length() > MAXIMO_LINK) {
            throw ExcecaoDeNegocio.validacao("O link de evidência deve ter no máximo 1000 caracteres.");
        }
        return valor;
    }

    private static String dias(int n) {
        return n == 1 ? "1 dia" : n + " dias";
    }
}
