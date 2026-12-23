package br.com.movieflix.datalake;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;

public class GenerateDatalake {

    private static final Random RANDOM = new Random(42);
    private static final int USER_COUNT = 300;
    private static final int RATING_COUNT = 3000;

    private record Movie(int id, String title, String genre, int year, String director, String imdbId) {}

    private static final List<Movie> MOVIES = List.of(
            new Movie(1, "The Shawshank Redemption", "Drama", 1994, "Frank Darabont", ""),
            new Movie(2, "The Godfather", "Drama", 1972, "Francis Ford Coppola", ""),
            new Movie(3, "Forrest Gump", "Drama", 1994, "Robert Zemeckis", ""),
            new Movie(4, "Fight Club", "Drama", 1999, "David Fincher", ""),
            new Movie(5, "Parasite", "Drama", 2019, "Bong Joon-ho", ""),
            new Movie(6, "Cidade de Deus", "Drama", 2002, "Fernando Meirelles", ""),
            new Movie(7, "Central do Brasil", "Drama", 1998, "Walter Salles", ""),
            new Movie(8, "Moonlight", "Drama", 2016, "Barry Jenkins", ""),
            new Movie(9, "The Dark Knight", "Action", 2008, "Christopher Nolan", ""),
            new Movie(10, "Mad Max: Fury Road", "Action", 2015, "George Miller", ""),
            new Movie(11, "Gladiator", "Action", 2000, "Ridley Scott", ""),
            new Movie(12, "John Wick", "Action", 2014, "Chad Stahelski", ""),
            new Movie(13, "Die Hard", "Action", 1988, "John McTiernan", ""),
            new Movie(14, "Tropa de Elite", "Action", 2007, "Jose Padilha", ""),
            new Movie(15, "Inception", "Sci-Fi", 2010, "Christopher Nolan", ""),
            new Movie(16, "The Matrix", "Sci-Fi", 1999, "Lana Wachowski", ""),
            new Movie(17, "Interstellar", "Sci-Fi", 2014, "Christopher Nolan", ""),
            new Movie(18, "Blade Runner 2049", "Sci-Fi", 2017, "Denis Villeneuve", ""),
            new Movie(19, "Arrival", "Sci-Fi", 2016, "Denis Villeneuve", ""),
            new Movie(20, "Dune", "Sci-Fi", 2021, "Denis Villeneuve", ""),
            new Movie(21, "Ex Machina", "Sci-Fi", 2014, "Alex Garland", ""),
            new Movie(22, "Superbad", "Comedy", 2007, "Greg Mottola", ""),
            new Movie(23, "The Grand Budapest Hotel", "Comedy", 2014, "Wes Anderson", ""),
            new Movie(24, "Bridesmaids", "Comedy", 2011, "Paul Feig", ""),
            new Movie(25, "Auto da Compadecida", "Comedy", 2000, "Guel Arraes", ""),
            new Movie(26, "Little Miss Sunshine", "Comedy", 2006, "Jonathan Dayton", ""),
            new Movie(27, "The Hangover", "Comedy", 2009, "Todd Phillips", ""),
            new Movie(28, "Get Out", "Horror", 2017, "Jordan Peele", ""),
            new Movie(29, "Hereditary", "Horror", 2018, "Ari Aster", ""),
            new Movie(30, "The Conjuring", "Horror", 2013, "James Wan", ""),
            new Movie(31, "A Quiet Place", "Horror", 2018, "John Krasinski", ""),
            new Movie(32, "The Shining", "Horror", 1980, "Stanley Kubrick", ""),
            new Movie(33, "It", "Horror", 2017, "Andy Muschietti", ""),
            new Movie(34, "Toy Story", "Animation", 1995, "John Lasseter", ""),
            new Movie(35, "Spirited Away", "Animation", 2001, "Hayao Miyazaki", ""),
            new Movie(36, "Coco", "Animation", 2017, "Lee Unkrich", ""),
            new Movie(37, "Spider-Man: Into the Spider-Verse", "Animation", 2018, "Bob Persichetti", ""),
            new Movie(38, "Up", "Animation", 2009, "Pete Docter", ""),
            new Movie(39, "Inside Out", "Animation", 2015, "Pete Docter", ""),
            new Movie(40, "Se7en", "Thriller", 1995, "David Fincher", ""),
            new Movie(41, "The Silence of the Lambs", "Thriller", 1991, "Jonathan Demme", ""),
            new Movie(42, "Gone Girl", "Thriller", 2014, "David Fincher", ""),
            new Movie(43, "Prisoners", "Thriller", 2013, "Denis Villeneuve", ""),
            new Movie(44, "Shutter Island", "Thriller", 2010, "Martin Scorsese", ""),
            new Movie(45, "Memento", "Thriller", 2000, "Christopher Nolan", ""),
            new Movie(46, "Knives Out", "Thriller", 2019, "Rian Johnson", ""),
            new Movie(47, "La La Land", "Romance", 2016, "Damien Chazelle", ""),
            new Movie(48, "Titanic", "Romance", 1997, "James Cameron", ""),
            new Movie(49, "Eternal Sunshine of the Spotless Mind", "Romance", 2004, "Michel Gondry", ""),
            new Movie(50, "Pride & Prejudice", "Romance", 2005, "Joe Wright", ""),
            new Movie(51, "Before Sunrise", "Romance", 1995, "Richard Linklater", "")
    );

    private static final List<String> COUNTRIES = List.of("Brazil", "Brazil", "Brazil", "Brazil", "Brazil", "Brazil", "Portugal", "Portugal", "United States", "United States", "United States", "Argentina", "Mexico", "Spain", "Germany", "Japan", "Canada");
    private static final List<String> FIRST = List.of("Ana", "Bruno", "Carla", "Diego", "Elisa", "Felipe", "Gabriela", "Hugo", "Isabela", "Joao", "Karina", "Lucas", "Marina", "Nicolas", "Olivia", "Pedro", "Quenia", "Rafael", "Sofia", "Tiago", "Ursula", "Vitor", "Wanda", "Yara");
    private static final List<String> LAST = List.of("Silva", "Santos", "Oliveira", "Souza", "Lima", "Pereira", "Costa", "Almeida", "Ribeiro", "Carvalho", "Gomes", "Martins");

    public static void main(String[] args) throws Exception {
        boolean useOmdb = List.of(args).contains("--omdb");
        Path output = Path.of("datalake").toAbsolutePath().normalize();
        Files.createDirectories(output);

        List<Movie> movies = new ArrayList<>(MOVIES);
        if (useOmdb) {
            String key = System.getenv("OMDB_API_KEY");
            if (key == null || key.isBlank()) throw new IllegalArgumentException("Defina OMDB_API_KEY para usar --omdb");
            movies = enrichWithOmdb(movies, key);
        }

        writeCsv(output.resolve("filmes.csv"),
                List.of("filme_id", "titulo", "genero", "ano_lancamento", "diretor", "imdb_id"),
                movies.stream().map(m -> List.of(String.valueOf(m.id()), m.title(), m.genre(), String.valueOf(m.year()), m.director(), m.imdbId())).toList());

        List<List<String>> users = new ArrayList<>();
        for (int id = 1; id <= USER_COUNT; id++) {
            String name = FIRST.get(RANDOM.nextInt(FIRST.size())) + " " + LAST.get(RANDOM.nextInt(LAST.size()));
            int age = Math.min(75, Math.max(13, (int) Math.round(RANDOM.nextGaussian(33, 13))));
            users.add(List.of(String.valueOf(id), name, String.valueOf(age), COUNTRIES.get(RANDOM.nextInt(COUNTRIES.size()))));
        }
        writeCsv(output.resolve("usuarios.csv"), List.of("usuario_id", "nome", "idade", "pais"), users);

        List<Double> quality = new ArrayList<>();
        for (int i = 0; i < movies.size(); i++) quality.add(2.6 + RANDOM.nextDouble() * 2.1);
        List<Double> weights = new ArrayList<>();
        for (int i = 0; i < movies.size(); i++) weights.add(Math.pow(1.0 - RANDOM.nextDouble(), -1.0 / 1.6));

        List<List<String>> ratings = new ArrayList<>();
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        int ratingId = 1;
        while (ratingId <= RATING_COUNT) {
            int userId = RANDOM.nextInt(USER_COUNT) + 1;
            int movieIndex = weightedMovieIndex(weights);
            int movieId = movies.get(movieIndex).id();
            String pair = userId + ":" + movieId;
            if (!seen.add(pair)) continue;

            int score = (int) Math.round(RANDOM.nextGaussian(quality.get(movieIndex), 0.9));
            score = Math.max(1, Math.min(5, score));
            int day = RANDOM.nextInt(28) + 1;
            int month = RANDOM.nextInt(12) + 1;
            ratings.add(List.of(String.valueOf(ratingId), String.valueOf(userId), String.valueOf(movieId), String.valueOf(score), String.format("2025-%02d-%02d", month, day)));
            ratingId++;
        }

        ratings.add(List.of(String.valueOf(ratingId++), "1", "1", "11", "2025-01-10"));
        ratings.add(List.of(String.valueOf(ratingId++), "2", "2", "0", "2025-01-11"));
        ratings.add(List.of(String.valueOf(ratingId++), "99999", "3", "4", "2025-02-01"));
        ratings.add(List.of(String.valueOf(ratingId++), "5", "99999", "4", "2025-02-02"));
        ratings.add(List.of(String.valueOf(ratingId++), "6", "4", "", "2025-02-03"));
        if (!ratings.isEmpty()) ratings.add(List.of(String.valueOf(ratingId), ratings.get(0).get(1), ratings.get(0).get(2), ratings.get(0).get(3), ratings.get(0).get(4)));

        writeCsv(output.resolve("avaliacoes.csv"), List.of("avaliacao_id", "usuario_id", "filme_id", "nota", "data_avaliacao"), ratings);
    }

    private static List<Movie> enrichWithOmdb(List<Movie> movies, String key) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        List<Movie> enriched = new ArrayList<>();

        for (Movie movie : movies) {
            String query = "apikey=" + encode(key) + "&t=" + encode(movie.title()) + "&y=" + movie.year();
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://www.omdbapi.com/?" + query)).timeout(Duration.ofSeconds(10)).GET().build();
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                JsonNode data = mapper.readTree(response.body());
                if (data.path("Response").asBoolean(false)) {
                    String genre = data.path("Genre").asText(movie.genre()).split(",", 2)[0].trim();
                    String director = data.path("Director").asText(movie.director());
                    String year = data.path("Year").asText(String.valueOf(movie.year()));
                    enriched.add(new Movie(movie.id(), movie.title(), genre, parseYear(year, movie.year()), director, data.path("imdbID").asText("")));
                } else {
                    enriched.add(movie);
                }
            } catch (IOException | InterruptedException exception) {
                System.out.println("  omdb falhou para " + movie.title() + ": " + exception.getMessage());
                enriched.add(movie);
            }
        }
        return enriched;
    }

    private static int parseYear(String year, int fallback) {
        try {
            return Integer.parseInt(year.replaceAll("[^0-9].*$", ""));
        } catch (Exception exception) {
            return fallback;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static int weightedMovieIndex(List<Double> weights) {
        double total = weights.stream().mapToDouble(Double::doubleValue).sum();
        double target = RANDOM.nextDouble() * total;
        double sum = 0;
        for (int i = 0; i < weights.size(); i++) {
            sum += weights.get(i);
            if (target <= sum) return i;
        }
        return weights.size() - 1;
    }

    private static void writeCsv(Path path, List<String> header, List<List<String>> rows) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(csvLine(header));
        for (List<String> row : rows) lines.add(csvLine(row));
        Files.write(path, lines, StandardCharsets.UTF_8);
        System.out.println(path.getFileName() + ": " + rows.size() + " linhas");
    }

    private static String csvLine(List<String> values) {
        List<String> escaped = new ArrayList<>();
        for (String value : values) {
            String text = value == null ? "" : value;
            escaped.add(text.indexOf(',') >= 0 || text.indexOf('"') >= 0 ? "\"" + text.replace("\"", "\"\"") + "\"" : text);
        }
        return String.join(",", escaped);
    }
}
