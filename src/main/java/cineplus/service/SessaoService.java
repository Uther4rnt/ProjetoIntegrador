package cineplus.service;

import cineplus.exception.NegocioException;
import cineplus.model.Filme;
import cineplus.model.Sessao;
import cineplus.repository.FilmeRepository;
import cineplus.repository.SessaoRepository;
import cineplus.repository.TransacaoManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Programação do cinema: cadastro de filmes com sessão, listagem e cancelamento.
 * Concentra as regras que estavam espalhadas em Cadastrarfilmes, FilmeDAO e ADM.
 */
public class SessaoService {

    private final FilmeRepository filmes;
    private final SessaoRepository sessoes;
    private final TransacaoManager transacao;
    private final Clock relogio;

    public SessaoService(FilmeRepository filmes, SessaoRepository sessoes,
                         TransacaoManager transacao, Clock relogio) {
        this.filmes = filmes;
        this.sessoes = sessoes;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /**
     * Cadastra a sessão para HOJE (as telas atuais só escolhem o horário, sem data).
     *
     * @param sala    texto da tela, ex.: "Sala 02" (só os dígitos importam)
     * @param horario texto da tela, ex.: "14:00"
     */
    public Sessao cadastrarFilmeComSessao(String titulo, String genero, String duracao,
                                          String sala, String horario) {
        return cadastrarFilmeComSessao(titulo, genero, duracao, sala, horario, LocalDate.now(relogio));
    }

    /**
     * Cadastra a sessão em uma data específica. A coluna Sessao.data_hora é DATETIME, então
     * a sessão precisa de data E hora (o desktop gravava só o texto "14:00").
     */
    public Sessao cadastrarFilmeComSessao(String titulo, String genero, String duracao,
                                          String sala, String horario, LocalDate data) {
        if (vazio(titulo) || vazio(genero)) {
            throw new NegocioException("Informe o título e o gênero do filme.");
        }
        if (data == null) {
            throw new NegocioException("Informe a data da sessão.");
        }
        int numeroSala = lerSala(sala);
        LocalDateTime dataHora = LocalDateTime.of(data, lerHorario(horario));
        Filme novoFilme = new Filme(null, titulo.trim(), genero.trim(), duracao == null ? "" : duracao.trim());

        // Filme e sessão são gravados juntos: se a sessão falhar, o filme também é desfeito.
        return transacao.executar(() -> {
            Filme filmeSalvo = filmes.salvar(novoFilme);
            return sessoes.salvar(new Sessao(null, filmeSalvo, numeroSala, dataHora, Sessao.STATUS_DISPONIVEL));
        });
    }

    public List<Sessao> listarSessoes() {
        return sessoes.listarAtivas();
    }

    public void cancelarSessao(int idSessao) {
        Sessao sessao = sessoes.buscarPorId(idSessao)
            .orElseThrow(() -> new NegocioException("Sessão não encontrada: " + idSessao));
        if (sessao.estaCancelada()) {
            throw new NegocioException("Esta sessão já foi cancelada.");
        }
        if (sessao.jaIniciada(LocalDateTime.now(relogio))) {
            throw new NegocioException("Não é permitido cancelar sessões já iniciadas ou concluídas!");
        }
        sessoes.atualizarStatus(idSessao, Sessao.STATUS_CANCELADA);
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static int lerSala(String sala) {
        String digitos = sala == null ? "" : sala.replaceAll("[^0-9]", "");
        if (digitos.isEmpty()) {
            throw new NegocioException("Sala inválida: '" + sala + "'");
        }
        return Integer.parseInt(digitos);
    }

    private static LocalTime lerHorario(String horario) {
        try {
            return LocalTime.parse(horario == null ? "" : horario.trim());
        } catch (DateTimeParseException e) {
            throw new NegocioException("Horário inválido: '" + horario + "' (use o formato HH:mm)");
        }
    }
}
