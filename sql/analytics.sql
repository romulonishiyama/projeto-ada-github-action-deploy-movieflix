-- =====================================================================
-- Consultas analiticas MovieFlix
-- Uso: docker compose exec -T db psql -U movieflix -d movieflix < sql/analytics.sql
-- =====================================================================

\echo '=== 1. Os 5 filmes mais populares (mais avaliacoes) ==='
SELECT m.titulo, m.genero, COUNT(*) AS total_avaliacoes, ROUND(AVG(r.nota), 2) AS nota_media
FROM dw.avaliacoes r
JOIN dw.filmes m ON m.filme_id = r.filme_id
GROUP BY m.filme_id, m.titulo, m.genero
ORDER BY total_avaliacoes DESC, nota_media DESC
LIMIT 5;

\echo '=== 2. Genero com a melhor avaliacao media ==='
SELECT m.genero, ROUND(AVG(r.nota), 2) AS nota_media, COUNT(*) AS total_avaliacoes
FROM dw.avaliacoes r
JOIN dw.filmes m ON m.filme_id = r.filme_id
GROUP BY m.genero
ORDER BY nota_media DESC;

\echo '=== 3. Pais que mais assiste (avalia) filmes ==='
SELECT pais, total_avaliacoes, usuarios_ativos
FROM mart.vw_avaliacoes_por_pais
LIMIT 5;

\echo '=== Data Mart: Top 10 filmes por genero (3 primeiros de cada) ==='
SELECT genero, posicao_genero, titulo, nota_media, total_avaliacoes
FROM mart.vw_top10_filmes_por_genero
WHERE posicao_genero <= 3
ORDER BY genero, posicao_genero;

\echo '=== Data Mart: Avaliacao media por faixa etaria ==='
SELECT * FROM mart.vw_nota_media_por_faixa_etaria;

\echo '=== Data Mart: Avaliacoes por pais ==='
SELECT * FROM mart.vw_avaliacoes_por_pais;
