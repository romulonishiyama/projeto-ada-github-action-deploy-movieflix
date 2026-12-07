package br.com.movieflix.rating;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

    List<Avaliacao> findByFilmeIdOrderByDtCriacaoDesc(Long filmeId);

    @Query("select avg(r.score) from Avaliacao r where r.filmeId = :filmeId")
    Double mediaAvaliacao(Long filmeId);

    long countByFilmeId(Long filmeId);
}
