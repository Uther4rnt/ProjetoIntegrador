package cineplus.service;

import cineplus.exception.NegocioException;
import cineplus.model.Filme;
import cineplus.model.Sessao;
import cineplus.repository.FilmeRepository;
import cineplus.repository.SessaoRepository;
import cineplus.repository.TransacaoManager;
import java.time.Clock;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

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
    public Sessao cadastrarFilmeComSessao(String titulo, String genero, String duracao,
                                          String sala, String horario) {
        if (vazio(titulo) || vazio(genero)) {
            throw new NegocioException("Informe o título e o gênero do filme.");
        }
        int numeroSala = lerSala(sala);
        LocalTime hora = lerHorario(horario);
        Filme novoFilme = new Filme(null, titulo.trim(), genero.trim(), duracao == null ? "" : duracao.trim());
        return transacao.executar(() -> {
            Filme filmeSalvo = filmes.salvar(novoFilme);
            return sessoes.salvar(new Sessao(null, filmeSalvo, numeroSala, hora, Sessao.STATUS_DISPONIVEL));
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
        if (sessao.jaIniciada(LocalTime.now(relogio))) {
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
