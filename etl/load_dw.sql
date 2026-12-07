-- =====================================================================
-- ETL: Data Lake (CSV em /datalake) -> staging -> Data Warehouse
-- Execucao:  docker compose run --rm etl
-- Idempotente: pode ser rodado varias vezes (recarrega tudo).
-- Requer que db/init/01_schema.sql ja tenha sido aplicado.
-- =====================================================================
\set ON_ERROR_STOP on
\echo '>> Extract: lendo CSVs do Data Lake'

BEGIN;

TRUNCATE stg.filmes, stg.usuarios, stg.avaliacoes;
TRUNCATE dw.avaliacoes, dw.filmes, dw.usuarios;

\copy stg.filmes  FROM '/datalake/filmes.csv'  WITH (FORMAT csv, HEADER true)
\copy stg.usuarios   FROM '/datalake/usuarios.csv'   WITH (FORMAT csv, HEADER true)
\copy stg.avaliacoes FROM '/datalake/avaliacoes.csv' WITH (FORMAT csv, HEADER true)

\echo '>> Transform + Load: staging -> DW'

INSERT INTO dw.filmes (filme_id, titulo, genero, ano_lancamento, diretor, imdb_id)
SELECT DISTINCT ON (filme_id::INT)
       filme_id::INT,
       TRIM(titulo),
       INITCAP(TRIM(genero)),
       NULLIF(TRIM(ano_lancamento), '')::SMALLINT,
       NULLIF(TRIM(diretor), ''),
       NULLIF(TRIM(imdb_id), '')
FROM stg.filmes
WHERE filme_id ~ '^\d+$' AND NULLIF(TRIM(titulo), '') IS NOT NULL AND NULLIF(TRIM(genero), '') IS NOT NULL
ORDER BY filme_id::INT;

INSERT INTO dw.usuarios (usuario_id, nome, idade, pais)
SELECT DISTINCT ON (usuario_id::INT)
       usuario_id::INT, TRIM(nome), idade::SMALLINT, TRIM(pais)
FROM stg.usuarios
WHERE usuario_id ~ '^\d+$' AND idade ~ '^\d+$' AND idade::INT BETWEEN 5 AND 120
  AND NULLIF(TRIM(nome), '') IS NOT NULL AND NULLIF(TRIM(pais), '') IS NOT NULL
ORDER BY usuario_id::INT;

-- Descarta: nota fora de 1..5 ou vazia, usuario/filme inexistentes e pares usuario/filme duplicados
INSERT INTO dw.avaliacoes (avaliacao_id, usuario_id, filme_id, nota, data_avaliacao)
SELECT DISTINCT ON (s.usuario_id::INT, s.filme_id::INT)
       s.avaliacao_id::INT, s.usuario_id::INT, s.filme_id::INT, s.nota::SMALLINT, s.data_avaliacao::DATE
FROM stg.avaliacoes s
JOIN dw.usuarios  u ON u.usuario_id  = s.usuario_id::INT
JOIN dw.filmes m ON m.filme_id = s.filme_id::INT
WHERE s.avaliacao_id ~ '^\d+$' AND s.usuario_id ~ '^\d+$' AND s.filme_id ~ '^\d+$'
  AND s.nota ~ '^[1-5]$'
ORDER BY s.usuario_id::INT, s.filme_id::INT, s.avaliacao_id::INT;

COMMIT;

\echo '>> Resumo da carga'
SELECT 'filmes'      AS tabela, (SELECT COUNT(*) FROM stg.filmes)     AS lidos_no_lake, (SELECT COUNT(*) FROM dw.filmes)     AS carregados_no_dw;
SELECT 'usuarios'    AS tabela, (SELECT COUNT(*) FROM stg.usuarios)   AS lidos_no_lake, (SELECT COUNT(*) FROM dw.usuarios)   AS carregados_no_dw;
SELECT 'avaliacoes'  AS tabela, (SELECT COUNT(*) FROM stg.avaliacoes) AS lidas_no_lake, (SELECT COUNT(*) FROM dw.avaliacoes) AS carregadas_no_dw;
