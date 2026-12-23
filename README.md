# MovieFlix Analytics

Plataforma de cadastro e avaliação de filmes com dashboard analítico. O projeto integra uma API Spring Boot, PostgreSQL, Nginx e um fluxo de dados **Data Lake → Staging → Data Warehouse → Data Mart**.

## Tecnologias

- Java 21 e Spring Boot 3
- Maven
- PostgreSQL 16
- Docker e Docker Compose
- Nginx
- JUnit 5 e H2
- GitHub Actions

## Como rodar

### Docker Compose

Pré-requisitos: Docker e Docker Compose.

```bash
docker compose up -d --build
docker compose ps
```

Acesse:

- Catálogo: http://localhost
- Dashboard: http://localhost/analytics.html
- Health check: http://localhost/actuator/health
- Swagger: http://localhost/swagger-ui/index.html

Carregue o Data Lake no Data Warehouse:

```bash
docker compose run --rm etl
```

Remova os containers mantendo os dados:

```bash
docker compose down
```

Remova também o volume do banco:

```bash
docker compose down -v
```

### Desenvolvimento local

Pré-requisitos: Java 21, Maven e PostgreSQL 16.

#### 1. Criar o banco `movieflix`

Conecte-se ao PostgreSQL:

```bash
psql -U postgres -d postgres
```

Dentro do prompt `postgres=#`, execute:

```sql
-- Cria o usuário caso ainda não exista
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'movieflix') THEN
    CREATE ROLE movieflix LOGIN PASSWORD 'movieflix';
  ELSE
    ALTER ROLE movieflix WITH LOGIN PASSWORD 'movieflix';
  END IF;
END
$$;

-- Apaga uma instalação anterior, se houver
DROP DATABASE IF EXISTS movieflix WITH (FORCE);

-- Cria o banco novo
CREATE DATABASE movieflix OWNER movieflix;

\q
```

> `DROP DATABASE` apaga todas as tabelas e dados de `movieflix`. Use apenas quando quiser recriar o banco do zero.

#### 2. Executar a aplicação

Na raiz do projeto:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/movieflix
export SPRING_DATASOURCE_USERNAME=movieflix
export SPRING_DATASOURCE_PASSWORD=movieflix
mvn spring-boot:run
```

A aplicação fica disponível em:

- http://localhost:8080
- http://localhost:8080/analytics.html
- http://localhost:8080/swagger-ui/index.html

#### 3. Inicializar os dados analíticos

Ainda na raiz do projeto, execute:

```bash
psql -h localhost -p 5432 -U movieflix -d movieflix \
  -v ON_ERROR_STOP=1 -f db/init/01_schema.sql

sed "s|/datalake|$(pwd)/datalake|g" etl/load_dw.sql |
psql -h localhost -p 5432 -U movieflix -d movieflix \
  -v ON_ERROR_STOP=1
```

Para gerar novamente os CSVs do Data Lake:

```bash
mvn compile exec:java \
  -Dexec.mainClass=br.com.movieflix.datalake.GenerateDatalake
```

## Configuração

O `docker-compose.yml` possui valores padrão e funciona sem arquivo adicional.

Para personalizar portas, banco ou credenciais, crie um `.env` a partir do exemplo:

```bash
cp .env.example .env
```

| Variável | Padrão | Uso |
|---|---:|---|
| `HTTP_PORT` | `80` | Porta HTTP do Nginx |
| `DB_PORT` | `5432` | Porta externa do PostgreSQL |
| `POSTGRES_DB` | `movieflix` | Nome do banco |
| `POSTGRES_USER` | `movieflix` | Usuário do banco |
| `POSTGRES_PASSWORD` | `movieflix` | Senha do banco |

Depois reinicie:

```bash
docker compose up -d --build
```

Os schemas analíticos são criados na primeira inicialização do volume PostgreSQL. Para recriar tudo:

```bash
docker compose down -v
docker compose up -d --build
```

## Arquitetura

```text
Usuário
  └─► Nginx :HTTP_PORT
        └─► Spring Boot :8080
              └─► PostgreSQL
                    ├─ public  (tabelas da API)
                    ├─ stg     (dados CSV brutos)
                    ├─ dw      (dados tipados e validados)
                    └─ mart    (views analíticas)

Data Lake (datalake/*.csv)
  └─► ETL (psql)
        └─► Data Warehouse
              └─► Data Mart
```

### Proxy reverso (Nginx)

O Nginx recebe as requisições na porta configurada por `HTTP_PORT` e encaminha para `app:8080`. As páginas, a API e o health check ficam disponíveis sem expor diretamente o Spring Boot.

## Banco de dados

- `public`: filmes e avaliações da aplicação.
- `stg`: staging em texto, espelho dos CSVs.
- `dw`: Data Warehouse tipado, com chave primária, chave estrangeira e validações.
- `mart`: views de negócio usadas pelo dashboard e pela API.

Arquivos relacionados:

- `db/init/00_schema_permissions.sh`
- `db/init/01_schema.sql`
- `etl/load_dw.sql`
- `sql/analytics.sql`

## Arquitetura de Dados (Data Lake, ETL, DW e Data Mart)

### Data Lake

Os dados brutos ficam em:

- `datalake/filmes.csv`
- `datalake/usuarios.csv`
- `datalake/avaliacoes.csv`

Para gerar novamente os dados sintéticos:

```bash
mvn compile exec:java \
  -Dexec.mainClass=br.com.movieflix.datalake.GenerateDatalake
```

### Executar o ETL (Data Lake → Data Warehouse)

Com o Docker Compose ativo:

```bash
docker compose run --rm etl
```

O ETL:

1. limpa as tabelas de staging;
2. copia os três CSVs;
3. converte os dados para o Data Warehouse;
4. descarta notas inválidas, usuários ou filmes inexistentes e duplicidades;
5. atualiza o Data Mart.

Execute o ETL depois de alterar os CSVs ou recriar o DW.

## API (GET, POST) e curls

### Filmes e avaliações

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/api/filmes` | Lista filmes |
| `GET` | `/api/filmes/{id}` | Busca um filme |
| `POST` | `/api/filmes` | Cadastra um filme |
| `GET` | `/api/filmes/{id}/avaliacoes` | Lista avaliações |
| `POST` | `/api/filmes/{id}/avaliacoes` | Cadastra uma avaliação |
| `GET` | `/actuator/health` | Verifica a saúde da aplicação |

Exemplo:

```bash
curl -X POST http://localhost/api/filmes \
  -H 'Content-Type: application/json' \
  -d '{"titulo":"Matrix","genero":"Sci-Fi","anoLancamento":1999,"diretor":"Wachowski"}'

curl http://localhost/api/filmes

curl -X POST http://localhost/api/filmes/1/avaliacoes \
  -H 'Content-Type: application/json' \
  -d '{"score":5,"avaliador":"ana"}'

curl http://localhost/api/filmes/1/avaliacoes
curl http://localhost/actuator/health
```

### Endpoints REST de Analytics e Dashboard

```bash
curl http://localhost/api/analytics
```

O endpoint retorna:

- resumo com totais de filmes, usuários e avaliações;
- cinco filmes mais populares;
- média por gênero;
- top 10 por gênero;
- média por faixa etária;
- avaliações por país.

A página `http://localhost/analytics.html` consulta esse endpoint ao abrir e ao clicar em **Atualizar dados**.

Dados cadastrados pela API ficam em `public`, não no DW. Execute o ETL para atualizá-los no Data Mart.

## Consultas Analíticas via SQL (Data Mart)

Execute todas as consultas de `sql/analytics.sql`:

```bash
docker compose exec -T db psql -U movieflix -d movieflix < sql/analytics.sql
```

Consulte diretamente:

```bash
docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM dw.avaliacoes LIMIT 10;"

docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM mart.vw_top10_filmes_por_genero LIMIT 10;"

docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM mart.vw_nota_media_por_faixa_etaria;"

docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM mart.vw_avaliacoes_por_pais;"
```

## Testes

```bash
mvn verify
```

Os testes JUnit usam H2 em memória e não dependem de PostgreSQL externo.

## CI/CD

O workflow em `.github/workflows/ci-cd.yml` executa em pull requests e pushes para `main`:

1. `mvn -B verify`;
2. build da imagem Docker;
3. smoke test com PostgreSQL;
4. publicação no Docker Hub em pushes para `main`.

Configure em **Settings → Secrets and variables → Actions**:

- `DOCKERHUB_USER`: usuário do Docker Hub;
- `DOCKERHUB_TOKEN`: token de acesso do Docker Hub.

## Estrutura

```text
.
├── src/main/java/br/com/movieflix/
│   ├── filme/                 # cadastro e listagem
│   ├── rating/                # avaliações
│   ├── analytics/             # API e consultas do DW/Mart
│   └── datalake/              # geração dos CSVs
├── src/main/resources/static/
│   ├── index.html             # catálogo
│   └── analytics.html         # dashboard
├── datalake/                  # CSV do Data Lake
├── db/init/                   # inicialização do PostgreSQL
├── etl/load_dw.sql            # carga Staging → DW
├── sql/analytics.sql          # consultas analíticas
├── Dockerfile
├── docker-compose.yml
├── .env.example
└── pom.xml
