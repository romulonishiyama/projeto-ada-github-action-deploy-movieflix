package br.com.movieflix.analytics;

import br.com.movieflix.analytics.AnalyticsRepository.*;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    public record AnalyticsDashboardResponse(
            boolean dwDisponivel,
            String mensagem,
            ResumoDw resumo,
            List<FilmePopular> top5FilmesPopulares,
            List<GeneroMedia> mediaPorGenero,
            List<TopFilmeGenero> top10PorGenero,
            List<FaixaEtariaMedia> mediaPorFaixaEtaria,
            List<PaisAvaliacoes> avaliacoesPorPais
    ) {
    }

    private final AnalyticsRepository repository;

    public AnalyticsController(AnalyticsRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public AnalyticsDashboardResponse dashboard() {
        try {
            ResumoDw resumo = repository.buscarResumo();
            List<FilmePopular> top5 = repository.buscarTop5FilmesPopulares();
            List<GeneroMedia> generos = repository.buscarMediaPorGenero();
            List<TopFilmeGenero> top10 = repository.buscarTop10PorGenero();
            List<FaixaEtariaMedia> faixas = repository.buscarMediaPorFaixaEtaria();
            List<PaisAvaliacoes> paises = repository.buscarAvaliacoesPorPais();

            String mensagem = resumo.totalAvaliacoes() == 0
                    ? "Data Warehouse inicializado, mas ainda sem dados. Execute: docker compose run --rm etl"
                    : null;

            return new AnalyticsDashboardResponse(true, mensagem, resumo, top5, generos, top10, faixas, paises);
        } catch (DataAccessException ex) {
            return new AnalyticsDashboardResponse(
                    false,
                    "Schemas analiticos (dw/mart) nao encontrados no banco atual. Suba o PostgreSQL com db/init/01_schema.sql e execute o ETL.",
                    new ResumoDw(0, 0, 0),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
        }
    }
}
