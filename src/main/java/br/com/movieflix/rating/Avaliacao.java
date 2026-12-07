package br.com.movieflix.rating;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "TB_AVALIACOES")
public class Avaliacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long filmeId;

    @Column(nullable = false)
    private int score;

    private String avaliador;

    @Column(nullable = false)
    private Instant dtCriacao = Instant.now();

    protected Avaliacao() {
    }

    public Avaliacao(Long filmeId, int score, String avaliador) {
        this.filmeId = filmeId;
        this.score = score;
        this.avaliador = avaliador;
    }

    public Long getId() {
        return id;
    }

    public Long getFilmeId() {
        return filmeId;
    }

    public int getScore() {
        return score;
    }

    public String getAvaliador() {
        return avaliador;
    }

    public Instant getDtCriacao() {
        return dtCriacao;
    }
}
