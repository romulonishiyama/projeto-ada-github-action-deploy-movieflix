package br.com.movieflix.filme;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_FILMES")
public class Filme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titulo;

    @Column(nullable = false)
    private String genero;

    private Integer anoLancamento;

    private String diretor;

    protected Filme() {
    }

    public Filme(String titulo, String genero, Integer anoLancamento, String diretor) {
        this.titulo = titulo;
        this.genero = genero;
        this.anoLancamento = anoLancamento;
        this.diretor = diretor;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getGenero() {
        return genero;
    }

    public Integer getAnoLancamento() {
        return anoLancamento;
    }

    public String getDiretor() {
        return diretor;
    }
}
