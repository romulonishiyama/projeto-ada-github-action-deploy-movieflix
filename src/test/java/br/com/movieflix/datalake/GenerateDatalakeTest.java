package br.com.movieflix.datalake;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GenerateDatalakeTest {

    @Test
    @SuppressWarnings("unchecked")
    void coletaOMDbEGravaCsvEmPortuguesComCamposCsvEscapados(@TempDir Path temporaryDirectory) throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("""
                {
                  "imdbID":"tt1234567",
                  "Title":"Filme de Teste",
                  "Year":"2020",
                  "Genre":"Action, Sci-Fi",
                  "Director":"Diretor, Convidado",
                  "Runtime":"105 min",
                  "Country":"United States, Canada",
                  "imdbRating":"8.1",
                  "Response":"True"
                }
                """);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

        Path output = temporaryDirectory.resolve("filmes.csv");
        GenerateDatalake collector = new GenerateDatalake(client, new ObjectMapper());

        assertEquals(1, collector.collect("test-key", List.of("tt1234567"), output));
        assertEquals(
                """
                filme_id,imdb_id,titulo,ano_lancamento,genero,diretor,duracao_minutos,pais,nota_imdb
                1,tt1234567,Filme de Teste,2020,"Ação, Ficção científica","Diretor, Convidado",105,"Estados Unidos, Canadá",8.1
                """.stripTrailing(),
                Files.readString(output).stripTrailing()
        );
    }
}
