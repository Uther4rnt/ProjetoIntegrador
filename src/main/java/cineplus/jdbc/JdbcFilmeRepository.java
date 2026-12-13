package cineplus.jdbc;

import cineplus.model.Filme;
import cineplus.repository.FilmeRepository;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class JdbcFilmeRepository implements FilmeRepository {

    private final ConexaoJdbc conexao;

    public JdbcFilmeRepository(ConexaoJdbc conexao) {
        this.conexao = conexao;
    }

    @Override
    public Filme salvar(Filme filme) {
        String sql = "INSERT INTO Filme (titulo, genero, duracao) VALUES (?, ?, ?)";
        return conexao.comConexao("Erro ao cadastrar o filme", c -> {
            try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                st.setString(1, filme.titulo());
                st.setString(2, filme.genero());
                st.setString(3, filme.duracao());
                st.executeUpdate();
                try (ResultSet chaves = st.getGeneratedKeys()) {
                    if (!chaves.next()) {
                        throw new SQLException("Falha ao obter o ID do filme inserido.");
                    }
                    return new Filme(chaves.getInt(1), filme.titulo(), filme.genero(), filme.duracao());
                }
            }
        });
    }
}
