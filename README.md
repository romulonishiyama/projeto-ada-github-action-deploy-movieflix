# MovieFlix Analytics

Plataforma simples de cadastro e avaliação de filmes + fluxo de dados que simula **Data Lake → Data Warehouse → Data Mart**.

## Arquitetura

```
                      ┌────────────────────── Docker Compose ──────────────────────┐
 Usuário ──HTTP:80──► │  Nginx (proxy reverso) ──► App Spring Boot :8080 ──► PostgreSQL │
 (DNS/DuckDNS)        │                                  (app_movies, app_ratings)  │
                      │                                                  │          │
                      │  ETL (psql) ◄── datalake/*.csv                   ▼          │
                      │      └────────► stg.* ─► dw.* ─► mart.* (views)  (mesmo BD) │
                      └─────────────────────────────────────────────────────────────┘

 GitHub ──push──► GitHub Actions: mvn verify → docker build → smoke test → push Docker Hub
```

| Camada | Onde | Descrição |
|---|---|---|
| Aplicação | `src/` | Spring Boot 3 (Java 21): Web, Data JPA, Validation, Actuator, driver PostgreSQL. API REST + página HTML em `/`. |
| Container | `Dockerfile` | Multi-stage: Maven/JDK 21 (build) → JRE 21 (runtime), roda como usuário não-root. |
| Proxy | `nginx/default.conf` | Nginx como proxy reverso para `app:8080`. A app não é exposta diretamente. |
| CI/CD | `.github/workflows/ci-cd.yml` | Testes JUnit → build da imagem → smoke test em `/actuator/health` → push no Docker Hub. |
| Data Lake | `datalake/` | CSVs brutos: `movies.csv`, `users.csv`, `ratings.csv` (inclui linhas sujas de propósito). |
| Staging/DW | `db/init/01_schema.sql`, `etl/load_dw.sql` | Schema `stg` (texto cru) e `dw` (tipado, com PK/FK/CHECK/UNIQUE). ETL faz limpeza e carga. |
| Data Mart | schema `mart` | Views de negócio sobre o DW. |
| Consultas | `sql/analytics.sql` | Perguntas de negócio respondidas em SQL. |

## Como rodar

Pré-requisito: Docker + Docker Compose.

```bash
# 1. Sobe banco, aplicação e Nginx
docker compose up -d --build

# 2. Aplicação (via Nginx)
open http://localhost            # página web
curl http://localhost/actuator/health

# 3. Carrega o Data Lake no Data Warehouse (ETL CSV -> PostgreSQL)
docker compose run --rm etl

# 4. Consultas analíticas / Data Mart
docker compose exec -T db psql -U movieflix -d movieflix < sql/analytics.sql
```

> Os schemas `stg`/`dw`/`mart` são criados apenas na **primeira** subida do volume. Para recriar do zero: `docker compose down -v`.

### API

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/movies` | Cadastra filme `{"title","genre","releaseYear","director"}` |
| GET | `/api/movies` | Lista filmes com nota média e nº de avaliações |
| GET | `/api/movies/{id}` | Detalhe do filme |
| POST | `/api/movies/{id}/ratings` | Avalia com nota 1–5 `{"score":5,"reviewer":"ana"}` |
| GET | `/api/movies/{id}/ratings` | Lista avaliações do filme |

```bash
curl -X POST http://localhost/api/movies -H 'Content-Type: application/json' \
  -d '{"title":"Matrix","genre":"Sci-Fi","releaseYear":1999,"director":"Wachowski"}'
curl -X POST http://localhost/api/movies/1/ratings -H 'Content-Type: application/json' \
  -d '{"score":5,"reviewer":"ana"}'
```

### Testes locais (sem Docker)

```bash
mvn verify        # JUnit com H2 em memória
```

## Pipeline CI/CD

Workflow: `.github/workflows/ci-cd.yml` (roda em push/PR para `main`).

1. `mvn verify` (JUnit).
2. Build da imagem Docker.
3. Smoke test: sobe o container ao lado de um Postgres (service container) e espera `/actuator/health` retornar `UP`.
4. Build multi-arquitetura com Docker Buildx/QEMU (`linux/amd64` e `linux/arm64`).
5. Push para o Docker Hub (`:latest` e `:<sha>`), **somente em push na `main`**.

Configure em *Settings → Secrets and variables → Actions*:

| Secret | Valor |
|---|---|
| `DOCKERHUB_USERNAME` | seu usuário no Docker Hub |
| `DOCKERHUB_TOKEN` | Access Token criado em Docker Hub → Account Settings → Security |

## Fluxo de dados

1. **Data Lake** – `datalake/*.csv`, dados brutos como chegam. Regenere com `python3 scripts/generate_datalake.py` (sintético, seed fixa) ou enriqueça com a API OMDb: `OMDB_API_KEY=... python3 scripts/generate_datalake.py --omdb`.
2. **Staging** – o ETL copia os CSVs (`\copy`) para `stg.*` como texto, sem validação.
3. **Data Warehouse** – o ETL converte tipos e descarta linhas inválidas: nota fora de 1–5 ou vazia, usuário/filme inexistente, par usuário/filme duplicado. O resumo da carga mostra lidas × carregadas (ex.: ratings 3006 → 3000).
4. **Data Mart** (views em `mart`):
   - `vw_top10_movies_by_genre` – top 10 por gênero (mín. 5 avaliações)
   - `vw_avg_rating_by_age_group` – nota média por faixa etária
   - `vw_ratings_by_country` – avaliações por país
5. **Consultas** (`sql/analytics.sql`): 5 filmes mais populares, gênero com melhor média, país que mais avalia.

## Domínio / DNS (opcional)

1. Crie um subdomínio gratuito em [duckdns.org](https://www.duckdns.org) apontando para o IP público do servidor.
2. Em `nginx/default.conf`, troque `server_name _;` pelo seu domínio.
3. `docker compose up -d` no servidor (porta 80 liberada no firewall).

## Estrutura

```
.
├── src/                       # aplicação Spring Boot + testes
├── Dockerfile
├── docker-compose.yml         # db + app + nginx (+ etl via profile)
├── nginx/default.conf
├── .github/workflows/ci-cd.yml
├── datalake/                  # CSVs brutos
├── db/init/01_schema.sql      # stg, dw, mart
├── etl/load_dw.sql            # CSV -> staging -> DW
├── sql/analytics.sql
└── scripts/generate_datalake.py
```
