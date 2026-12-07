package br.com.movieflix.filme;

import br.com.movieflix.rating.Avaliacao;
import br.com.movieflix.rating.AvaliacaoRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/filmes")
public class FilmeController {

    public record FilmeRequest(@NotBlank String titulo, @NotBlank String genero, Integer anoLancamento,
                               String diretor) {
    }

    public record AvaliacaoRequest(@Min(1) @Max(5) int score, String avaliador) {
    }

    public record FilmeResponse(Long id, String titulo, String genero, Integer anoLancamento, String diretor,
                                Double mediaAvaliacao, long quantidadeAvaliacoes) {
    }

    public record AvaliacaoResponse(Long id, int score, String avaliador, Instant dtCriacao) {
    }

    private final FilmeRepository filmes;
    private final AvaliacaoRepository avaliacoes;

    public FilmeController(FilmeRepository filmes, AvaliacaoRepository avaliacoes) {
        this.filmes = filmes;
        this.avaliacoes = avaliacoes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FilmeResponse criar(@Valid @RequestBody FilmeRequest req) {
        Filme salvo = filmes.save(new Filme(req.titulo(), req.genero(), req.anoLancamento(), req.diretor()));
        return toResponse(salvo);
    }

    @GetMapping
    public List<FilmeResponse> listarTodosFilmes() {
        return filmes.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public FilmeResponse buscarFilme(@PathVariable Long id) {
        return toResponse(buscarFilmePorId(id));
    }

    @PostMapping("/{id}/avaliacoes")
    @ResponseStatus(HttpStatus.CREATED)
    public AvaliacaoResponse avaliacao(@PathVariable Long id, @Valid @RequestBody AvaliacaoRequest req) {
        buscarFilmePorId(id);
        Avaliacao r = avaliacoes.save(new Avaliacao(id, req.score(), req.avaliador()));
        return new AvaliacaoResponse(r.getId(), r.getScore(), r.getAvaliador(), r.getDtCriacao());
    }

    @GetMapping("/{id}/avaliacoes")
    public List<AvaliacaoResponse> listaAvaliacoes(@PathVariable Long id) {
        buscarFilmePorId(id);
        return avaliacoes.findByFilmeIdOrderByDtCriacaoDesc(id).stream()
                .map(r -> new AvaliacaoResponse(r.getId(), r.getScore(), r.getAvaliador(), r.getDtCriacao()))
                .toList();
    }

    private Filme buscarFilmePorId(Long id) {
        return filmes.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Filme nao encontrado"));
    }

    private FilmeResponse toResponse(Filme m) {
        return new FilmeResponse(m.getId(), m.getTitulo(), m.getGenero(), m.getAnoLancamento(), m.getDiretor(),
                avaliacoes.mediaAvaliacao(m.getId()), avaliacoes.countByFilmeId(m.getId()));
    }
}
