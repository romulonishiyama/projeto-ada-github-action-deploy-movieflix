package br.com.movieflix.analytics;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AnalyticsRepository {

    public record ResumoDw(long totalFilmes, long totalUsuarios, long totalAvaliacoes) {
    }

    public record FilmePopular(String titulo, String genero, long totalAvaliacoes, double notaMedia) {
    }

    public record GeneroMedia(String genero, double notaMedia, long totalAvaliacoes) {
    }

    public record TopFilmeGenero(String genero, int posicaoGenero, String titulo, Integer anoLancamento,
                                 double notaMedia, long totalAvaliacoes) {
    }

    public record FaixaEtariaMedia(String faixaEtaria, double notaMedia, long totalAvaliacoes) {
    }

    public record PaisAvaliacoes(String pais, long totalAvaliacoes, long usuariosAtivos, long filmesDistintos,
                                 double notaMedia) {
    }

    private final JdbcTemplate jdbc;

    public AnalyticsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ResumoDw buscarResumo() {
        return jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM dw.filmes)     AS total_filmes,
                       (SELECT COUNT(*) FROM dw.usuarios)   AS total_usuarios,
                       (SELECT COUNT(*) FROM dw.avaliacoes) AS total_avaliacoes
                """, (rs, rowNum) -> new ResumoDw(
                rs.getLong("total_filmes"),
                rs.getLong("total_usuarios"),
                rs.getLong("total_avaliacoes")
        ));
    }

    public List<FilmePopular> buscarTop5FilmesPopulares() {
        return jdbc.query("""
                SELECT m.titulo,
                       m.genero,
                       COUNT(*)                                      AS total_avaliacoes,
                       ROUND(AVG(CAST(r.nota AS DECIMAL(10, 2))), 2) AS nota_media
                FROM dw.avaliacoes r
                JOIN dw.filmes m ON m.filme_id = r.filme_id
                GROUP BY m.filme_id, m.titulo, m.genero
                ORDER BY total_avaliacoes DESC, nota_media DESC, m.titulo ASC
                LIMIT 5
                """, (rs, rowNum) -> new FilmePopular(
                rs.getString("titulo"),
                rs.getString("genero"),
                rs.getLong("total_avaliacoes"),
                rs.getDouble("nota_media")
        ));
    }

    public List<GeneroMedia> buscarMediaPorGenero() {
        return jdbc.query("""
                SELECT m.genero,
                       ROUND(AVG(CAST(r.nota AS DECIMAL(10, 2))), 2) AS nota_media,
                       COUNT(*)                                      AS total_avaliacoes
                FROM dw.avaliacoes r
                JOIN dw.filmes m ON m.filme_id = r.filme_id
                GROUP BY m.genero
                ORDER BY nota_media DESC, total_avaliacoes DESC, m.genero ASC
                """, (rs, rowNum) -> new GeneroMedia(
                rs.getString("genero"),
                rs.getDouble("nota_media"),
                rs.getLong("total_avaliacoes")
        ));
    }

    public List<TopFilmeGenero> buscarTop10PorGenero() {
        return jdbc.query("""
                SELECT genero, posicao_genero, titulo, ano_lancamento, nota_media, total_avaliacoes
                FROM mart.vw_top10_filmes_por_genero
                ORDER BY genero ASC, posicao_genero ASC
                """, (rs, rowNum) -> new TopFilmeGenero(
                rs.getString("genero"),
                rs.getInt("posicao_genero"),
                rs.getString("titulo"),
                toInteger(rs.getObject("ano_lancamento")),
                rs.getDouble("nota_media"),
                rs.getLong("total_avaliacoes")
        ));
    }

    public List<FaixaEtariaMedia> buscarMediaPorFaixaEtaria() {
        return jdbc.query("""
                SELECT faixa_etaria, nota_media, total_avaliacoes
                FROM mart.vw_nota_media_por_faixa_etaria
                """, (rs, rowNum) -> new FaixaEtariaMedia(
                rs.getString("faixa_etaria"),
                rs.getDouble("nota_media"),
                rs.getLong("total_avaliacoes")
        ));
    }

    public List<PaisAvaliacoes> buscarAvaliacoesPorPais() {
        return jdbc.query("""
                SELECT pais, total_avaliacoes, usuarios_ativos, filmes_distintos, nota_media
                FROM mart.vw_avaliacoes_por_pais
                """, (rs, rowNum) -> new PaisAvaliacoes(
                rs.getString("pais"),
                rs.getLong("total_avaliacoes"),
                rs.getLong("usuarios_ativos"),
                rs.getLong("filmes_distintos"),
                rs.getDouble("nota_media")
        ));
    }

    private static Integer toInteger(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }
}
