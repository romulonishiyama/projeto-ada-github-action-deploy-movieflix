package br.com.movieflix;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.closeTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FilmeControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Test
    @DisplayName("Endpoint de saúde está ativo")
    void endpointDeSaudeEstaAtivo() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Cria um filme e registra avaliações")
    void criaFilmeEAvaliacoes() throws Exception {
        String body = """
                {"titulo":"Matrix","genero":"Sci-Fi","anoLancamento":1999,"diretor":"Wachowski"}""";
        String response = mvc.perform(post("/api/filmes").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode movie = mapper.readTree(response);
        long id = movie.get("id").asLong();

        for (int score : new int[]{5, 4}) {
            mvc.perform(post("/api/filmes/" + id + "/avaliacoes").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"score\":" + score + ",\"avaliador\":\"ana\"}"))
                    .andExpect(status().isCreated());
        }

        mvc.perform(get("/api/filmes/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAvaliacoes").value(2))
                .andExpect(jsonPath("$.mediaAvaliacao").value(closeTo(4.5, 0.001)));
    }

    @Test
    @DisplayName("Rejeita uma nota de avaliação inválida")
    void rejeitaNotaInvalida() throws Exception {
        String response = mvc.perform(post("/api/filmes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Teste\",\"genero\":\"Drama\"}"))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(response).get("id").asLong();

        mvc.perform(post("/api/filmes/" + id + "/avaliacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":9}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Retorna não encontrado para filme desconhecido")
    void filmeDesconhecidoRetornaNaoEncontrado() throws Exception {
        mvc.perform(get("/api/filmes/99999")).andExpect(status().isNotFound());
    }
}
