package cineplus.repository;

import cineplus.model.Sessao;
import java.util.List;
import java.util.Optional;

public interface SessaoRepository {
    Sessao salvar(Sessao sessao);
    List<Sessao> listarAtivas();
    Optional<Sessao> buscarPorId(int idSessao);
    void atualizarStatus(int idSessao, String novoStatus);
}
