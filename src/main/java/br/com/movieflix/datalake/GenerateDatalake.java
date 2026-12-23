package br.com.movieflix.datalake;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class GenerateDatalake {

    private final HttpClient client;
    private final ObjectMapper mapper;

    public GenerateDatalake() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), new ObjectMapper());
    }

    GenerateDatalake(HttpClient client, ObjectMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("OMDB_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Defina a variável OMDB_API_KEY.");
        }

        Path output = Path.of(args.length > 0 ? args[0] : "datalake/filmes.csv");
        int count = new GenerateDatalake().collect(apiKey.trim(), IMDB_IDS, output);
        System.out.printf("Coleta concluída: %d filmes em %s%n", count, output.toAbsolutePath());
    }

    public int collect(String apiKey, List<String> ids, Path output) throws Exception {
        List<String> lines = new ArrayList<>();

        for (int i = 0; i < ids.size(); i++) {
            OmdbMovieResponse movie = fetch(apiKey, ids.get(i));

            if (!movie.found()) {
                throw new IOException("Filme não encontrado: " + ids.get(i)
                        + (movie.error() == null ? "" : " - " + movie.error()));
            }

            validate(movie);
            lines.add(toCsv(i + 1, movie));
        }

        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }

        List<String> csv = new ArrayList<>();
        csv.add(HEADER);
        csv.addAll(lines);
        Files.write(output, csv, StandardCharsets.UTF_8);
        return lines.size();
    }

    public OmdbMovieResponse fetch(String apiKey, String imdbId) throws IOException, InterruptedException {
        String query = "apikey=" + encode(apiKey) + "&i=" + encode(imdbId);
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://www.omdbapi.com/" + "?" + query))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("OMDb retornou HTTP " + response.statusCode() + " para " + imdbId);
        }

        return mapper.readValue(response.body(), OmdbMovieResponse.class);
    }

    private static void validate(OmdbMovieResponse movie) throws IOException {
        for (String value : List.of(movie.imdbId(), movie.title(), movie.year(), movie.genre(),
                movie.director(), movie.runtime(), movie.country(), movie.imdbRating())) {
            if (value == null || value.isBlank() || value.equalsIgnoreCase("N/A")) {
                throw new IOException("Resposta incompleta da OMDb para " + movie.imdbId());
            }
        }
    }

    private static String toCsv(int id, OmdbMovieResponse movie) {
        return String.join(",",
                String.valueOf(id),
                csv(movie.imdbId()),
                csv(movie.title()),
                csv(year(movie.year())),
                csv(traduzirGenero(movie.genre())),
                csv(movie.director()),
                csv(digits(movie.runtime())),
                csv(traduzirPais(movie.country())),
                csv(movie.imdbRating())
        );
    }

    private static String year(String value) {
        String digits = value.replaceAll("[^0-9]", "");
        return digits.length() >= 4 ? digits.substring(0, 4) : "N/A";
    }

    private static String digits(String value) {
        String result = value.replaceAll("[^0-9]", "");
        return result.isEmpty() ? "N/A" : result;
    }

    private static String csv(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static String traduzirGenero(String genero) {
        if (genero == null) return "";
        return java.util.Arrays.stream(genero.split(","))
                .map(String::trim)
                .map(part -> switch (part) {
                    case "Action" -> "Ação";
                    case "Adventure" -> "Aventura";
                    case "Animation" -> "Animação";
                    case "Biography" -> "Biografia";
                    case "Comedy" -> "Comédia";
                    case "Crime" -> "Crime";
                    case "Drama" -> "Drama";
                    case "Family" -> "Família";
                    case "Fantasy" -> "Fantasia";
                    case "Horror" -> "Terror";
                    case "Mystery" -> "Mistério";
                    case "Romance" -> "Romance";
                    case "Sci-Fi" -> "Ficção científica";
                    case "Thriller" -> "Suspense";
                    case "History" -> "História";
                    default -> part;
                })
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private static String traduzirPais(String pais) {
        if (pais == null) return "";
        return java.util.Arrays.stream(pais.split(","))
                .map(String::trim)
                .map(part -> switch (part) {
                    case "United States" -> "Estados Unidos";
                    case "United Kingdom" -> "Reino Unido";
                    case "Brazil" -> "Brasil";
                    case "South Korea" -> "Coreia do Sul";
                    case "New Zealand" -> "Nova Zelândia";
                    case "Australia" -> "Austrália";
                    case "Germany" -> "Alemanha";
                    case "Japan" -> "Japão";
                    case "Canada" -> "Canadá";
                    case "Mexico" -> "México";
                    case "Spain" -> "Espanha";
                    case "Argentina" -> "Argentina";
                    case "Portugal" -> "Portugal";
                    case "Italy" -> "Itália";
                    case "France" -> "França";
                    default -> part;
                })
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static final String HEADER =
            "filme_id,imdb_id,titulo,ano_lancamento,genero,diretor,duracao_minutos,pais,nota_imdb";

    private static final List<String> IMDB_IDS = List.of(
            "tt0110912", "tt0120737", "tt0167260", "tt4154796", "tt1160419", "tt15239678",
            "tt15398776", "tt4633694", "tt2380307", "tt0910970", "tt0114709", "tt2096673",
            "tt0172495", "tt1392190", "tt0114369", "tt0102926", "tt1130884", "tt8946378",
            "tt2278388", "tt0829482", "tt1119646", "tt0861739", "tt0140888"
    );

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OmdbMovieResponse(
            @JsonProperty("imdbID") String imdbId,
            @JsonProperty("Title") String title,
            @JsonProperty("Year") String year,
            @JsonProperty("Genre") String genre,
            @JsonProperty("Director") String director,
            @JsonProperty("Runtime") String runtime,
            @JsonProperty("Country") String country,
            @JsonProperty("imdbRating") String imdbRating,
            @JsonProperty("Response") String response,
            @JsonProperty("Error") String error
    ) {
        public boolean found() {
            return "True".equalsIgnoreCase(response);
        }
    }
}
