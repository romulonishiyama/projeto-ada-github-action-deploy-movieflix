-- =====================================================================
-- MovieFlix - estrutura analitica (executa na 1a subida do container db)
--   stg  : area de staging (texto cru, espelho dos CSVs do Data Lake)
--   dw   : Data Warehouse (dados tipados, limpos e com integridade)
--   mart : Data Mart (visoes de negocio sobre o DW)
-- As tabelas tb_filmes / tb_avaliacoes (schema public) sao criadas pela aplicacao.
-- =====================================================================

CREATE SCHEMA IF NOT EXISTS public;

CREATE SCHEMA IF NOT EXISTS stg;
CREATE SCHEMA IF NOT EXISTS dw;
CREATE SCHEMA IF NOT EXISTS mart;

-- ---------- STAGING ----------
CREATE TABLE IF NOT EXISTS stg.filmes (
    filme_id TEXT, imdb_id TEXT, titulo TEXT, ano_lancamento TEXT, genero TEXT,
    diretor TEXT, duracao_minutos TEXT, pais TEXT, nota_imdb TEXT
);
CREATE TABLE IF NOT EXISTS stg.usuarios (
    usuario_id TEXT, nome_completo TEXT, email TEXT, idade TEXT, pais TEXT,
    plano_assinatura TEXT, data_cadastro TEXT
);
CREATE TABLE IF NOT EXISTS stg.avaliacoes (
    avaliacao_id TEXT, usuario_id TEXT, filme_id TEXT, nota TEXT, assistido_em TEXT, dispositivo TEXT
);

-- ---------- DATA WAREHOUSE ----------
CREATE TABLE IF NOT EXISTS dw.filmes (
    filme_id      INTEGER PRIMARY KEY,
    titulo         VARCHAR(200) NOT NULL,
    genero         VARCHAR(50)  NOT NULL,
    ano_lancamento  SMALLINT,
    diretor      VARCHAR(120),
    imdb_id       VARCHAR(20) NOT NULL,
    runtime_minutes SMALLINT,
    country VARCHAR(200),
    imdb_rating NUMERIC(3, 1) CHECK (imdb_rating BETWEEN 0 AND 10)
);

CREATE TABLE IF NOT EXISTS dw.usuarios (
    usuario_id   INTEGER PRIMARY KEY,
    nome      VARCHAR(120) NOT NULL,
    idade       SMALLINT NOT NULL CHECK (idade BETWEEN 5 AND 120),
    pais   VARCHAR(60)  NOT NULL,
    email VARCHAR(200),
    plano_assinatura VARCHAR(30),
    data_cadastro DATE
);

CREATE TABLE IF NOT EXISTS dw.avaliacoes (
    avaliacao_id INTEGER PRIMARY KEY,
    usuario_id   INTEGER  NOT NULL REFERENCES dw.usuarios(usuario_id),
    filme_id  INTEGER  NOT NULL REFERENCES dw.filmes(filme_id),
    nota    NUMERIC(4, 2) NOT NULL CHECK (nota BETWEEN 0 AND 5),
    data_avaliacao TIMESTAMPTZ NOT NULL,
    dispositivo VARCHAR(40),
    UNIQUE (usuario_id, filme_id)
);

CREATE INDEX IF NOT EXISTS idx_avaliacoes_filme ON dw.avaliacoes(filme_id);
CREATE INDEX IF NOT EXISTS idx_avaliacoes_usuario ON dw.avaliacoes(usuario_id);

-- ---------- DATA MART ----------

-- Top 10 filmes mais bem avaliados por genero (minimo de 5 avaliacoes para evitar vies)
CREATE OR REPLACE VIEW mart.vw_top10_filmes_por_genero AS
SELECT genero, posicao_genero, titulo, ano_lancamento, nota_media, total_avaliacoes
FROM (
    SELECT m.genero,
           m.titulo,
           m.ano_lancamento,
           ROUND(AVG(r.nota), 2)  AS nota_media,
           COUNT(*)               AS total_avaliacoes,
           ROW_NUMBER() OVER (
               PARTITION BY m.genero
               ORDER BY AVG(r.nota) DESC, COUNT(*) DESC, m.titulo
           ) AS posicao_genero
    FROM dw.avaliacoes r
    JOIN dw.filmes  m ON m.filme_id = r.filme_id
    GROUP BY m.filme_id, m.genero, m.titulo, m.ano_lancamento
    HAVING COUNT(*) >= 5
) ranked
WHERE posicao_genero <= 10;

-- Avaliacao media por faixa etaria
CREATE OR REPLACE VIEW mart.vw_nota_media_por_faixa_etaria AS
SELECT CASE
           WHEN u.idade < 18 THEN '< 18'
           WHEN u.idade <= 24 THEN '18-24'
           WHEN u.idade <= 34 THEN '25-34'
           WHEN u.idade <= 44 THEN '35-44'
           WHEN u.idade <= 59 THEN '45-59'
           ELSE '60+'
       END                        AS faixa_etaria,
       ROUND(AVG(r.nota), 2)    AS nota_media,
       COUNT(*)                   AS total_avaliacoes
FROM dw.avaliacoes r
JOIN dw.usuarios   u ON u.usuario_id = r.usuario_id
GROUP BY 1
ORDER BY MIN(u.idade);

-- Numero de avaliacoes por pais
CREATE OR REPLACE VIEW mart.vw_avaliacoes_por_pais AS
SELECT u.pais,
       COUNT(*)                     AS total_avaliacoes,
       COUNT(DISTINCT u.usuario_id) AS usuarios_ativos,
       COUNT(DISTINCT r.filme_id)   AS filmes_distintos,
       ROUND(AVG(r.nota), 2)        AS nota_media
FROM dw.avaliacoes r
JOIN dw.usuarios   u ON u.usuario_id = r.usuario_id
GROUP BY u.pais
ORDER BY total_avaliacoes DESC;
