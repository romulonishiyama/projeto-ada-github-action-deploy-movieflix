-- =====================================================================
-- ETL: Data Lake (CSV em portugues) -> Staging -> Data Warehouse
-- Execucao: docker compose run --rm etl
-- Recarrega os dados completos a cada execucao.
-- Requer db/init/01_schema.sql aplicado.
-- =====================================================================
\set ON_ERROR_STOP on
\echo '>> Extract: lendo CSVs do Data Lake'

BEGIN;

TRUNCATE stg.filmes, stg.usuarios, stg.avaliacoes;
TRUNCATE dw.avaliacoes, dw.filmes, dw.usuarios;

\copy stg.filmes FROM '/datalake/filmes.csv' WITH (FORMAT csv, HEADER true)
\copy stg.usuarios FROM '/datalake/usuarios.csv' WITH (FORMAT csv, HEADER true)
\copy stg.avaliacoes FROM '/datalake/avaliacoes.csv' WITH (FORMAT csv, HEADER true)

\echo '>> Transform + Load: Staging -> DW'

WITH dados AS (
    SELECT CASE WHEN filme_id ~ '^\d+$' THEN filme_id::INTEGER END AS filme_id,
           NULLIF(TRIM(imdb_id), '') AS imdb_id,
           NULLIF(TRIM(titulo), '') AS titulo,
           CASE WHEN ano_lancamento ~ '^\d{4}$' THEN ano_lancamento::SMALLINT END AS ano_lancamento,
           NULLIF(TRIM(genero), '') AS genero,
           NULLIF(TRIM(diretor), '') AS diretor,
           CASE WHEN duracao_minutos ~ '^\d+$' THEN duracao_minutos::SMALLINT END AS duracao,
           NULLIF(TRIM(pais), '') AS pais,
           CASE
               WHEN nota_imdb ~ '^\d+(\.\d+)?$'
                AND nota_imdb::NUMERIC BETWEEN 0 AND 10
               THEN nota_imdb::NUMERIC(3, 1)
           END AS nota_imdb
    FROM stg.filmes
)
INSERT INTO dw.filmes
    (filme_id, titulo, genero, ano_lancamento, diretor, imdb_id, runtime_minutes, country, imdb_rating)
SELECT DISTINCT ON (filme_id)
       filme_id, titulo, INITCAP(genero), ano_lancamento, diretor,
       imdb_id, duracao, pais, nota_imdb
FROM dados
WHERE filme_id IS NOT NULL
  AND titulo IS NOT NULL
  AND genero IS NOT NULL
  AND imdb_id IS NOT NULL
ORDER BY filme_id;

WITH dados AS (
    SELECT CASE WHEN usuario_id ~ '^\d+$' THEN usuario_id::INTEGER END AS usuario_id,
           NULLIF(TRIM(nome_completo), '') AS nome,
           NULLIF(TRIM(email), '') AS email,
           CASE WHEN idade ~ '^\d+$' THEN idade::SMALLINT END AS idade,
           NULLIF(TRIM(pais), '') AS pais,
           NULLIF(TRIM(plano_assinatura), '') AS plano,
           CASE WHEN data_cadastro ~ '^\d{4}-\d{2}-\d{2}$' THEN data_cadastro::DATE END AS data_cadastro
    FROM stg.usuarios
)
INSERT INTO dw.usuarios
    (usuario_id, nome, idade, pais, email, plano_assinatura, data_cadastro)
SELECT DISTINCT ON (usuario_id)
       usuario_id, nome, idade, pais, email, plano, data_cadastro
FROM dados
WHERE usuario_id IS NOT NULL
  AND nome IS NOT NULL
  AND idade BETWEEN 5 AND 120
  AND pais IS NOT NULL
ORDER BY usuario_id;

WITH dados AS (
    SELECT CASE WHEN avaliacao_id ~ '^\d+$' THEN avaliacao_id::INTEGER END AS avaliacao_id,
           CASE WHEN usuario_id ~ '^\d+$' THEN usuario_id::INTEGER END AS usuario_id,
           CASE WHEN filme_id ~ '^\d+$' THEN filme_id::INTEGER END AS filme_id,
           CASE
               WHEN nota ~ '^\d+(\.\d+)?$'
                AND nota::NUMERIC BETWEEN 0 AND 10
               THEN (nota::NUMERIC / 2)::NUMERIC(4, 2)
           END AS nota,
           CASE
               WHEN assistido_em ~ '^\d{4}-\d{2}-\d{2}T'
               THEN assistido_em::TIMESTAMPTZ
           END AS assistido_em,
           NULLIF(TRIM(dispositivo), '') AS dispositivo
    FROM stg.avaliacoes
)
INSERT INTO dw.avaliacoes
    (avaliacao_id, usuario_id, filme_id, nota, data_avaliacao, dispositivo)
SELECT DISTINCT ON (dados.usuario_id, dados.filme_id)
       dados.avaliacao_id, dados.usuario_id, dados.filme_id,
       dados.nota, dados.assistido_em, dados.dispositivo
FROM dados
JOIN dw.usuarios u ON u.usuario_id = dados.usuario_id
JOIN dw.filmes m ON m.filme_id = dados.filme_id
WHERE dados.avaliacao_id IS NOT NULL
  AND dados.nota IS NOT NULL
  AND dados.assistido_em IS NOT NULL
ORDER BY dados.usuario_id, dados.filme_id, dados.avaliacao_id;

COMMIT;

\echo '>> Resumo da carga'
SELECT 'filmes' AS tabela,
       (SELECT COUNT(*) FROM stg.filmes) AS lidos_no_lake,
       (SELECT COUNT(*) FROM dw.filmes) AS carregados_no_dw;
SELECT 'usuarios' AS tabela,
       (SELECT COUNT(*) FROM stg.usuarios) AS lidos_no_lake,
       (SELECT COUNT(*) FROM dw.usuarios) AS carregados_no_dw;
SELECT 'avaliacoes' AS tabela,
       (SELECT COUNT(*) FROM stg.avaliacoes) AS lidos_no_lake,
       (SELECT COUNT(*) FROM dw.avaliacoes) AS carregados_no_dw;
