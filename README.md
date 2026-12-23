# MovieFlix

MovieFlix é uma aplicação web para cadastrar filmes e registrar avaliações, com API REST e dashboard de indicadores. No Docker Compose, o Nginx atua como proxy reverso para a aplicação Spring Boot, que persiste os dados operacionais no PostgreSQL.

Para análises, os CSVs em `datalake/` são carregados pelo ETL em uma área de Staging, validados e transformados no Data Warehouse; views do Data Mart alimentam o dashboard e as consultas SQL. Os metadados dos filmes podem ser coletados da OMDb; usuários e avaliações são fontes CSV separadas. A aplicação é empacotada em container e testada/publicada pelo GitHub Actions.

## Tecnologias

- Java 21 e Spring Boot 3
- Maven
- PostgreSQL 16
- Docker e Docker Compose
- Nginx
- JUnit 5 e H2
- GitHub Actions
- OMDb API (coleta dos metadados de filmes)

## Como rodar

### Docker Compose

Pré-requisitos: Docker e Docker Compose. Execute os comandos na pasta que contém `docker-compose.yml`.

```bash
docker compose up -d
docker compose ps
```

O Compose sobe PostgreSQL, aplicação e Nginx. Acesse:

- Catálogo: http://localhost
- Dashboard: http://localhost/analytics.html
- Health check: http://localhost/actuator/health
- Swagger: http://localhost/swagger-ui/index.html

Para carregar `filmes.csv`, `usuarios.csv` e `avaliacoes.csv` no Data Warehouse, execute o ETL depois que o banco estiver saudável:

```bash
docker compose run --rm etl
```

O dashboard de Analytics precisa que o ETL já tenha criado os dados do DW.

Se você já tinha subido o projeto com o schema antigo, os scripts de inicialização não alteram tabelas existentes. Para recriar o banco com o schema dos novos CSVs, pare os serviços e remova o volume:

```bash
docker compose down -v
docker compose up -d --build
docker compose run --rm etl
```

`down -v` apaga permanentemente o banco e os dados salvos nele.

Para parar os serviços sem apagar o banco:

```bash
docker compose down
```

## Arquitetura

```text
Navegador ──HTTP──► Nginx ──► Spring Boot ──► PostgreSQL
                         └─ proxy para a API e as páginas

Data Lake (CSV) ──► ETL ──► Staging ──► Data Warehouse ──► Data Mart
```

### Proxy reverso (Nginx)

No Compose, o Nginx recebe as requisições na porta `HTTP_PORT` (80 por padrão) e encaminha para a aplicação na porta interna 8080. O Spring Boot não publica sua porta diretamente no host.

## Banco de dados

O PostgreSQL contém schemas com propósitos diferentes:

- `public`: tabelas de filmes e avaliações usadas pela API.
- `stg`: cópia dos dados CSV antes da validação.
- `dw`: dados limpos e tipados para análise.
- `mart`: views analíticas consultadas pelo dashboard.

No Docker Compose, os dados ficam no volume `pgdata`. Os scripts em `db/init/` criam os schemas analíticos na primeira inicialização desse volume. O Hibernate usa `ddl-auto=update` para criar/atualizar as tabelas da API sem apagar os filmes e avaliações cadastrados ao reiniciar a aplicação. O ETL recarrega por completo `stg` e `dw` sempre que é executado.

## API REST

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/api/filmes` | Lista filmes com média e quantidade de avaliações |
| `GET` | `/api/filmes/{id}` | Busca um filme |
| `POST` | `/api/filmes` | Cadastra um filme |
| `GET` | `/api/filmes/{id}/avaliacoes` | Lista avaliações do filme |
| `POST` | `/api/filmes/{id}/avaliacoes` | Cadastra uma avaliação (nota de 1 a 5) |
| `GET` | `/api/analytics` | Retorna indicadores do DW e do Data Mart |
| `GET` | `/actuator/health` | Verifica a saúde da aplicação |

Com Docker Compose nos valores padrão, os curls usam `http://localhost`. No desenvolvimento local, substitua por `http://localhost:8080`.

Cadastrar um filme:

```bash
curl -X POST http://localhost/api/filmes \
  -H 'Content-Type: application/json' \
  -d '{"titulo":"Matrix","genero":"Sci-Fi","anoLancamento":1999,"diretor":"Wachowski"}'
```

Listar filmes:

```bash
curl http://localhost/api/filmes
```

Cadastrar uma avaliação (substitua `1` pelo ID do filme):

```bash
curl -X POST http://localhost/api/filmes/1/avaliacoes \
  -H 'Content-Type: application/json' \
  -d '{"score":5,"avaliador":"ana"}'
```

Listar avaliações de um filme:

```bash
curl http://localhost/api/filmes/1/avaliacoes
```

Consultar os dados de Analytics:

```bash
curl http://localhost/api/analytics
```

O dashboard em `/analytics.html` consulta `/api/analytics` ao abrir e quando o botão **Atualizar dados** é clicado. O botão apenas consulta os dados existentes; não executa o ETL.

## Configuração

O `docker-compose.yml` tem valores padrão e funciona sem arquivo adicional. Para personalizar portas, banco ou credenciais, crie um arquivo `.env` na raiz do projeto com os valores que deseja alterar:

```dotenv
HTTP_PORT=8080
DB_PORT=5433
POSTGRES_DB=movieflix
POSTGRES_USER=movieflix
POSTGRES_PASSWORD=altere-esta-senha
```

| Variável | Padrão | Uso |
|---|---:|---|
| `HTTP_PORT` | `80` | Porta publicada pelo Nginx |
| `DB_PORT` | `5432` | Porta publicada pelo PostgreSQL |
| `POSTGRES_DB` | `movieflix` | Nome do banco |
| `POSTGRES_USER` | `movieflix` | Usuário do banco |
| `POSTGRES_PASSWORD` | `movieflix` | Senha do banco |

Após criar ou alterar `.env`, recrie os serviços:

```bash
docker compose up -d --build
```

Os scripts em `db/init/` são executados automaticamente somente na primeira inicialização do volume PostgreSQL. Alterar o nome do banco ou usuário não migra um volume existente. Para inicializar o banco com novas configurações, remova o volume com `docker compose down -v` e suba novamente; isso apaga permanentemente os dados persistidos.

## Arquitetura de Dados

- **Data Lake:** arquivos `filmes.csv`, `usuarios.csv` e `avaliacoes.csv` em `datalake/`. O coletor da OMDb gera somente `filmes.csv`; os outros arquivos são fontes de entrada independentes.
- **Staging (`stg`):** tabelas que recebem os valores dos CSVs antes da validação.
- **Data Warehouse (`dw`):** tabelas tipadas e validadas para análise.
- **Data Mart (`mart`):** views com agregações usadas pelo dashboard e pelas consultas analíticas.

O schema e as tabelas estão definidos em `db/init/01_schema.sql`. O processo de extração, transformação e carga está em `etl/load_dw.sql`. Os CSVs de usuários e avaliações são arquivos de entrada separados; o coletor OMDb gera somente o CSV de filmes.

### Gerar os dados do Data Lake

O coletor consulta os títulos definidos no código à OMDb e grava os metadados retornados em `datalake/filmes.csv`. É necessária uma chave válida:

```bash
export OMDB_API_KEY="sua_chave_da_OMDb"
mvn compile exec:java \
  -Dexec.mainClass=br.com.movieflix.datalake.GenerateDatalake
```

O arquivo contém `filme_id`, `imdb_id`, `titulo`, `ano_lancamento`, `genero`, `diretor`, `duracao_minutos`, `pais` e `nota_imdb`. Os metadados vêm da resposta da OMDb; gênero e país são traduzidos para português no CSV. O identificador numérico `filme_id` relaciona os filmes às avaliações. Se a chave for inválida ou algum filme não for encontrado, a execução para e não substitui `filmes.csv`. Esse coletor não cria nem altera `usuarios.csv` e `avaliacoes.csv`.

O ETL também precisa dos arquivos `datalake/usuarios.csv` e `datalake/avaliacoes.csv`, em português: `usuario_id,nome_completo,email,idade,pais,plano_assinatura,data_cadastro` e `avaliacao_id,usuario_id,filme_id,nota,assistido_em,dispositivo`, respectivamente. Esses arquivos não são fornecidos pela OMDb nem criados pelo coletor de filmes.

### Executar o ETL (Data Lake → Data Warehouse)

Com o PostgreSQL do Compose em execução:

```bash
docker compose run --rm etl
```

O ETL limpa os dados anteriores de Staging e DW, copia `filmes.csv`, `usuarios.csv` e `avaliacoes.csv` para `stg.*`, valida e converte os registros e grava os válidos em `dw.*`. Avaliações fora da escala 0–10, usuários ou filmes inexistentes e duplicidades são descartados. As notas válidas são convertidas para a escala 0–5 usada pelo dashboard. O script termina exibindo quantas linhas foram lidas e carregadas.

O ETL pode ser executado novamente para recarregar os dados. Execute-o depois de alterar ou gerar novamente qualquer CSV. As views `mart.*` consultam o DW e refletem os dados carregados.

### Consultas Analíticas via SQL (Data Mart)

Para executar as consultas do projeto:

```bash
docker compose exec -T db psql -U movieflix -d movieflix < sql/analytics.sql
```

Listar até 10 avaliações do Data Warehouse:

```bash
docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM dw.avaliacoes LIMIT 10;"
```

Consultar os 10 filmes mais bem avaliados por gênero:

```bash
docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM mart.vw_top10_filmes_por_genero LIMIT 10;"
```

Consultar a nota média por faixa etária:

```bash
docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM mart.vw_nota_media_por_faixa_etaria;"
```

Consultar as avaliações por país:

```bash
docker compose exec db psql -U movieflix -d movieflix \
  -c "SELECT * FROM mart.vw_avaliacoes_por_pais;"
```

Os comandos acima usam os valores padrão. Se configurou outro usuário ou banco no `.env`, substitua `movieflix` pelos valores correspondentes.

## Desenvolvimento local

Pré-requisitos: Java 21, Maven e PostgreSQL 16 instalado e em execução.

### 1. Criar o usuário e o banco

Conecte-se ao PostgreSQL como administrador:

```bash
psql -U postgres -d postgres
```

No prompt do PostgreSQL, crie o usuário `movieflix` (se ainda não existir):

O `CREATE DATABASE movieflix;` cria o banco; o `ALTER DATABASE` define `movieflix` como proprietário. Se o banco já existir, não execute esses comandos novamente. Para recriá-lo do zero, conectado ao banco `postgres`, execute `DROP DATABASE movieflix WITH (FORCE);` e depois repita os comandos abaixo. Isso apaga todos os dados de `movieflix`.

```sql
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'movieflix') THEN
    CREATE ROLE movieflix LOGIN PASSWORD 'movieflix';
  ELSE
    ALTER ROLE movieflix WITH LOGIN PASSWORD 'movieflix';
  END IF;
END
$$;

CREATE DATABASE movieflix;
ALTER DATABASE movieflix OWNER TO movieflix;

\q
```

### 2. Criar as estruturas analíticas e carregar os CSVs

Na raiz do projeto, aplique o schema analítico e execute o ETL localmente:

```bash
psql -h localhost -p 5432 -U movieflix -d movieflix \
  -v ON_ERROR_STOP=1 -f db/init/01_schema.sql

sed "s|/datalake|$(pwd)/datalake|g" etl/load_dw.sql |
  psql -h localhost -p 5432 -U movieflix -d movieflix \
    -v ON_ERROR_STOP=1
```

O `psql` pode solicitar a senha do usuário `movieflix` (por padrão, `movieflix`). O primeiro comando cria os schemas analíticos; o segundo carrega os CSVs em Staging e os transforma para o DW.

### 3. Iniciar a aplicação

Na raiz do projeto:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/movieflix
export SPRING_DATASOURCE_USERNAME=movieflix
export SPRING_DATASOURCE_PASSWORD=movieflix
mvn spring-boot:run
```

A aplicação fica disponível em:

- Catálogo: http://localhost:8080
- Dashboard: http://localhost:8080/analytics.html
- Health check: http://localhost:8080/actuator/health
- Swagger: http://localhost:8080/swagger-ui/index.html

## Testes

```bash
mvn verify
```

Os testes JUnit usam H2 em memória e não precisam de um PostgreSQL externo.

## CI/CD

O workflow `.github/workflows/ci-cd.yml` executa em pull requests e pushes para `main`. Ele roda `mvn -B verify`, constrói a imagem, faz um smoke test com PostgreSQL e, em pushes para `main`, publica imagens `linux/amd64` e `linux/arm64` no Docker Hub.

Configure estes secrets no GitHub em **Settings → Secrets and variables → Actions**:

- `DOCKERHUB_USER`: usuário do Docker Hub.
- `DOCKERHUB_TOKEN`: token de acesso do Docker Hub.

## Estrutura do projeto

```text
.
├── src/main/java/br/com/movieflix/
│   ├── filme/                 # cadastro e listagem de filmes
│   ├── rating/                # avaliações
│   ├── analytics/             # API e consultas analíticas
│   └── datalake/              # geração dos CSVs
├── src/main/resources/
│   └── static/                # catálogo e dashboard
├── src/test/                  # testes automatizados
├── datalake/                  # CSVs de origem
├── db/init/                   # inicialização do PostgreSQL no Compose
├── etl/load_dw.sql            # carga Staging → DW
├── sql/analytics.sql          # consultas analíticas
├── nginx/default.conf         # proxy reverso para a aplicação
├── Dockerfile
├── docker-compose.yml
└── pom.xml
```
