package br.com.movieflix;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AnalyticsControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    @DisplayName("Serve pagina HTML do Data Mart")
    void servePaginaHtmlAnalytics() throws Exception {
        mvc.perform(get("/analytics.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MovieFlix Analytics")));
    }

    @Test
    @DisplayName("Retorna dwDisponivel false quando schemas analiticos nao existem")
    void retornaIndisponivelSemSchemasAnaliticos() throws Exception {
        limparSchemasAnaliticos();

        mvc.perform(get("/api/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dwDisponivel").value(false))
                .andExpect(jsonPath("$.top5FilmesPopulares", hasSize(0)))
                .andExpect(jsonPath("$.top10PorGenero", hasSize(0)));
    }

    @Test
    @DisplayName("Retorna consultas analiticas e views do Data Mart populados")
    void retornaDadosDoDataMart() throws Exception {
        criarEPopularDwEMart();
        try {
            mvc.perform(get("/api/analytics"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dwDisponivel").value(true))
                    .andExpect(jsonPath("$.resumo.totalFilmes").value(2))
                    .andExpect(jsonPath("$.resumo.totalUsuarios").value(5))
                    .andExpect(jsonPath("$.resumo.totalAvaliacoes").value(6))
                    .andExpect(jsonPath("$.top5FilmesPopulares", hasSize(2)))
                    .andExpect(jsonPath("$.top5FilmesPopulares[0].titulo").value("The Matrix"))
                    .andExpect(jsonPath("$.top5FilmesPopulares[0].totalAvaliacoes").value(5))
                    .andExpect(jsonPath("$.mediaPorGenero", hasSize(2)))
                    .andExpect(jsonPath("$.mediaPorGenero[0].genero").value("Sci-Fi"))
                    .andExpect(jsonPath("$.top10PorGenero", hasSize(1)))
                    .andExpect(jsonPath("$.top10PorGenero[0].titulo").value("The Matrix"))
                    .andExpect(jsonPath("$.mediaPorFaixaEtaria", hasSize(2)))
                    .andExpect(jsonPath("$.avaliacoesPorPais", hasSize(2)))
                    .andExpect(jsonPath("$.avaliacoesPorPais[0].pais").value("Brazil"))
                    .andExpect(jsonPath("$.avaliacoesPorPais[0].totalAvaliacoes").value(4));
        } finally {
            limparSchemasAnaliticos();
        }
    }

    private void criarEPopularDwEMart() {
        limparSchemasAnaliticos();

        jdbc.execute("CREATE SCHEMA dw");
        jdbc.execute("CREATE SCHEMA mart");

        jdbc.execute("""
                CREATE TABLE dw.filmes (
                    filme_id INTEGER PRIMARY KEY,
                    titulo VARCHAR(200) NOT NULL,
                    genero VARCHAR(50) NOT NULL,
                    ano_lancamento SMALLINT,
                    diretor VARCHAR(120),
                    imdb_id VARCHAR(20)
                )
                """);
        jdbc.execute("""
                CREATE TABLE dw.usuarios (
                    usuario_id INTEGER PRIMARY KEY,
                    nome VARCHAR(120) NOT NULL,
                    idade SMALLINT NOT NULL,
                    pais VARCHAR(60) NOT NULL
                )
                """);
        jdbc.execute("""
                CREATE TABLE dw.avaliacoes (
                    avaliacao_id INTEGER PRIMARY KEY,
                    usuario_id INTEGER NOT NULL,
                    filme_id INTEGER NOT NULL,
                    nota SMALLINT NOT NULL,
                    data_avaliacao DATE NOT NULL
                )
                """);

        jdbc.execute("""
                CREATE VIEW mart.vw_top10_filmes_por_genero AS
                SELECT genero, posicao_genero, titulo, ano_lancamento, nota_media, total_avaliacoes
                FROM (
                    SELECT m.genero,
                           m.titulo,
                           m.ano_lancamento,
                           ROUND(AVG(CAST(r.nota AS DECIMAL(10, 2))), 2) AS nota_media,
                           COUNT(*) AS total_avaliacoes,
                           ROW_NUMBER() OVER (
                               PARTITION BY m.genero
                               ORDER BY AVG(CAST(r.nota AS DECIMAL(10, 2))) DESC, COUNT(*) DESC, m.titulo
                           ) AS posicao_genero
                    FROM dw.avaliacoes r
                    JOIN dw.filmes m ON m.filme_id = r.filme_id
                    GROUP BY m.filme_id, m.genero, m.titulo, m.ano_lancamento
                    HAVING COUNT(*) >= 5
                ) ranked
                WHERE posicao_genero <= 10
                """);

        jdbc.execute("""
                CREATE VIEW mart.vw_nota_media_por_faixa_etaria AS
                SELECT faixa_etaria,
                       ROUND(AVG(CAST(nota AS DECIMAL(10, 2))), 2) AS nota_media,
                       COUNT(*) AS total_avaliacoes
                FROM (
                    SELECT CASE
                               WHEN u.idade < 18 THEN '< 18'
                               WHEN u.idade <= 24 THEN '18-24'
                               WHEN u.idade <= 34 THEN '25-34'
                               WHEN u.idade <= 44 THEN '35-44'
                               WHEN u.idade <= 59 THEN '45-59'
                               ELSE '60+'
                           END AS faixa_etaria,
                           u.idade,
                           r.nota
                    FROM dw.avaliacoes r
                    JOIN dw.usuarios u ON u.usuario_id = r.usuario_id
                ) base
                GROUP BY faixa_etaria
                ORDER BY MIN(idade)
                """);

        jdbc.execute("""
                CREATE VIEW mart.vw_avaliacoes_por_pais AS
                SELECT u.pais,
                       COUNT(*) AS total_avaliacoes,
                       COUNT(DISTINCT u.usuario_id) AS usuarios_ativos,
                       COUNT(DISTINCT r.filme_id) AS filmes_distintos,
                       ROUND(AVG(CAST(r.nota AS DECIMAL(10, 2))), 2) AS nota_media
                FROM dw.avaliacoes r
                JOIN dw.usuarios u ON u.usuario_id = r.usuario_id
                GROUP BY u.pais
                ORDER BY total_avaliacoes DESC
                """);

        jdbc.execute("""
                INSERT INTO dw.filmes (filme_id, titulo, genero, ano_lancamento, diretor, imdb_id) VALUES
                (1, 'The Matrix', 'Sci-Fi', 1999, 'Lana Wachowski', 'tt0133093'),
                (2, 'Forrest Gump', 'Drama', 1994, 'Robert Zemeckis', 'tt0109830')
                """);

        jdbc.execute("""
                INSERT INTO dw.usuarios (usuario_id, nome, idade, pais) VALUES
                (1, 'Ana Silva', 22, 'Brazil'),
                (2, 'Bruno Costa', 28, 'Brazil'),
                (3, 'Carla Souza', 31, 'Brazil'),
                (4, 'Diego Lima', 33, 'Portugal'),
                (5, 'Elisa Dias', 21, 'Portugal')
                """);

        jdbc.execute("""
                INSERT INTO dw.avaliacoes (avaliacao_id, usuario_id, filme_id, nota, data_avaliacao) VALUES
                (1, 1, 1, 5, '2025-01-10'),
                (2, 2, 1, 5, '2025-01-11'),
                (3, 3, 1, 4, '2025-01-12'),
                (4, 4, 1, 5, '2025-01-13'),
                (5, 5, 1, 5, '2025-01-14'),
                (6, 1, 2, 4, '2025-01-15')
                """);
    }

    private void limparSchemasAnaliticos() {
        jdbc.execute("DROP SCHEMA IF EXISTS mart CASCADE");
        jdbc.execute("DROP SCHEMA IF EXISTS dw CASCADE");
    }
}
