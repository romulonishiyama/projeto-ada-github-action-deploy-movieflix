#!/usr/bin/env python3
"""Gera os CSVs brutos do Data Lake (filmes.csv, usuarios.csv, avaliacoes.csv).

Uso:
    python3 scripts/generate_datalake.py            # dados sinteticos (sem internet)
    OMDB_API_KEY=xxxx python3 scripts/generate_datalake.py --omdb
        # enriquece filmes.csv com dados reais da API omdbapi.com (genero, ano, diretor, imdbID)

Somente biblioteca padrao. Usa seed fixa: a mesma execucao gera sempre os mesmos arquivos.
Algumas linhas "sujas" sao inseridas de proposito para o ETL ter o que tratar.
"""
import csv
import json
import os
import random
import sys
import urllib.parse
import urllib.request
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "datalake"
random.seed(42)

# (titulo, genero principal, ano, diretor)
MOVIES = [
    ("The Shawshank Redemption", "Drama", 1994, "Frank Darabont"),
    ("The Godfather", "Drama", 1972, "Francis Ford Coppola"),
    ("Forrest Gump", "Drama", 1994, "Robert Zemeckis"),
    ("Fight Club", "Drama", 1999, "David Fincher"),
    ("Parasite", "Drama", 2019, "Bong Joon-ho"),
    ("Cidade de Deus", "Drama", 2002, "Fernando Meirelles"),
    ("Central do Brasil", "Drama", 1998, "Walter Salles"),
    ("Moonlight", "Drama", 2016, "Barry Jenkins"),
    ("The Dark Knight", "Action", 2008, "Christopher Nolan"),
    ("Mad Max: Fury Road", "Action", 2015, "George Miller"),
    ("Gladiator", "Action", 2000, "Ridley Scott"),
    ("John Wick", "Action", 2014, "Chad Stahelski"),
    ("Die Hard", "Action", 1988, "John McTiernan"),
    ("Tropa de Elite", "Action", 2007, "Jose Padilha"),
    ("Inception", "Sci-Fi", 2010, "Christopher Nolan"),
    ("The Matrix", "Sci-Fi", 1999, "Lana Wachowski"),
    ("Interstellar", "Sci-Fi", 2014, "Christopher Nolan"),
    ("Blade Runner 2049", "Sci-Fi", 2017, "Denis Villeneuve"),
    ("Arrival", "Sci-Fi", 2016, "Denis Villeneuve"),
    ("Dune", "Sci-Fi", 2021, "Denis Villeneuve"),
    ("Ex Machina", "Sci-Fi", 2014, "Alex Garland"),
    ("Superbad", "Comedy", 2007, "Greg Mottola"),
    ("The Grand Budapest Hotel", "Comedy", 2014, "Wes Anderson"),
    ("Bridesmaids", "Comedy", 2011, "Paul Feig"),
    ("Auto da Compadecida", "Comedy", 2000, "Guel Arraes"),
    ("Little Miss Sunshine", "Comedy", 2006, "Jonathan Dayton"),
    ("The Hangover", "Comedy", 2009, "Todd Phillips"),
    ("Get Out", "Horror", 2017, "Jordan Peele"),
    ("Hereditary", "Horror", 2018, "Ari Aster"),
    ("The Conjuring", "Horror", 2013, "James Wan"),
    ("A Quiet Place", "Horror", 2018, "John Krasinski"),
    ("The Shining", "Horror", 1980, "Stanley Kubrick"),
    ("It", "Horror", 2017, "Andy Muschietti"),
    ("Toy Story", "Animation", 1995, "John Lasseter"),
    ("Spirited Away", "Animation", 2001, "Hayao Miyazaki"),
    ("Coco", "Animation", 2017, "Lee Unkrich"),
    ("Spider-Man: Into the Spider-Verse", "Animation", 2018, "Bob Persichetti"),
    ("Up", "Animation", 2009, "Pete Docter"),
    ("Inside Out", "Animation", 2015, "Pete Docter"),
    ("Se7en", "Thriller", 1995, "David Fincher"),
    ("The Silence of the Lambs", "Thriller", 1991, "Jonathan Demme"),
    ("Gone Girl", "Thriller", 2014, "David Fincher"),
    ("Prisoners", "Thriller", 2013, "Denis Villeneuve"),
    ("Shutter Island", "Thriller", 2010, "Martin Scorsese"),
    ("Memento", "Thriller", 2000, "Christopher Nolan"),
    ("Knives Out", "Thriller", 2019, "Rian Johnson"),
    ("La La Land", "Romance", 2016, "Damien Chazelle"),
    ("Titanic", "Romance", 1997, "James Cameron"),
    ("Eternal Sunshine of the Spotless Mind", "Romance", 2004, "Michel Gondry"),
    ("Pride & Prejudice", "Romance", 2005, "Joe Wright"),
    ("Before Sunrise", "Romance", 1995, "Richard Linklater"),
]

COUNTRIES = ["Brazil"] * 6 + ["Portugal"] * 2 + ["United States"] * 3 + ["Argentina", "Mexico", "Spain", "Germany", "Japan", "Canada"]
FIRST = ["Ana", "Bruno", "Carla", "Diego", "Elisa", "Felipe", "Gabriela", "Hugo", "Isabela", "Joao", "Karina", "Lucas",
         "Marina", "Nicolas", "Olivia", "Pedro", "Quenia", "Rafael", "Sofia", "Tiago", "Ursula", "Vitor", "Wanda", "Yara"]
LAST = ["Silva", "Santos", "Oliveira", "Souza", "Lima", "Pereira", "Costa", "Almeida", "Ribeiro", "Carvalho", "Gomes", "Martins"]

N_USERS = 300
N_RATINGS = 3000


def write(name, header, rows):
    OUT.mkdir(exist_ok=True)
    with open(OUT / name, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(header)
        w.writerows(rows)
    print(f"{name}: {len(rows)} linhas")


def omdb_enrich(rows, key):
    out = []
    for movie_id, title, genre, year, director in rows:
        q = urllib.parse.urlencode({"apikey": key, "t": title, "y": year})
        try:
            with urllib.request.urlopen(f"https://www.omdbapi.com/?{q}", timeout=10) as r:
                data = json.load(r)
        except Exception as e:  # sem rede / chave invalida: mantem o dado sintetico
            print(f"  omdb falhou para {title}: {e}")
            out.append((movie_id, title, genre, year, director, ""))
            continue
        if data.get("Response") == "True":
            genre = data.get("Genre", genre).split(",")[0].strip() or genre
            director = data.get("Director", director)
            out.append((movie_id, title, genre, data.get("Year", year), director, data.get("imdbID", "")))
        else:
            out.append((movie_id, title, genre, year, director, ""))
    return out


def main():
    movies = [(i + 1, t, g, y, d) for i, (t, g, y, d) in enumerate(MOVIES)]
    movies = [m + ("",) for m in movies]
    if "--omdb" in sys.argv:
        key = os.environ.get("OMDB_API_KEY")
        if not key:
            sys.exit("Defina OMDB_API_KEY para usar --omdb")
        movies = omdb_enrich([m[:5] for m in movies], key)
    write("filmes.csv", ["filme_id", "titulo", "genero", "ano_lancamento", "diretor", "imdb_id"], movies)

    users = []
    for uid in range(1, N_USERS + 1):
        name = f"{random.choice(FIRST)} {random.choice(LAST)}"
        age = int(min(75, max(13, random.gauss(33, 13))))
        users.append((uid, name, age, random.choice(COUNTRIES)))
    write("usuarios.csv", ["usuario_id", "nome", "idade", "pais"], users)

    # cada filme tem uma "qualidade" propria e popularidade desigual
    quality = {m[0]: random.uniform(2.6, 4.7) for m in movies}
    weights = [random.paretovariate(1.6) for _ in movies]
    ratings = []
    seen = set()
    rid = 1
    while len(ratings) < N_RATINGS:
        u = random.randint(1, N_USERS)
        m = random.choices([x[0] for x in movies], weights=weights)[0]
        if (u, m) in seen:
            continue
        seen.add((u, m))
        score = max(1, min(5, round(random.gauss(quality[m], 0.9))))
        day = random.randint(1, 28)
        month = random.randint(1, 12)
        ratings.append((rid, u, m, score, f"2025-{month:02d}-{day:02d}"))
        rid += 1

    # linhas sujas (o ETL descarta): nota invalida, usuario/filme inexistente, duplicata
    ratings.append((rid, 1, 1, 11, "2025-01-10")); rid += 1
    ratings.append((rid, 2, 2, 0, "2025-01-11")); rid += 1
    ratings.append((rid, 99999, 3, 4, "2025-02-01")); rid += 1
    ratings.append((rid, 5, 99999, 4, "2025-02-02")); rid += 1
    ratings.append((rid, 6, 4, "", "2025-02-03")); rid += 1
    ratings.append((rid, *ratings[0][1:])); rid += 1  # duplicata do primeiro par usuario/filme
    write("avaliacoes.csv", ["avaliacao_id", "usuario_id", "filme_id", "nota", "data_avaliacao"], ratings)


if __name__ == "__main__":
    main()
