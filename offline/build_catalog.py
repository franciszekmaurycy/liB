"""Offline pipeline: eksport katalogu książek i wyliczenie wektorów TF-IDF + SVD."""

from __future__ import annotations

import json
import re
import sqlite3
import sys
from pathlib import Path

from sklearn.decomposition import TruncatedSVD
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.preprocessing import Normalizer

DEFAULT_DB = Path(__file__).resolve().parent.parent.parent.parent / "library" / "library.db"
OUTPUT_JSON = Path(__file__).resolve().parent.parent / "data" / "catalog.json"

STOP_WORDS = {
    "oraz", "czyli", "przez", "jako", "ktory", "ktora", "ktore", "ktorych",
    "jest", "beda", "albo", "tego", "tych", "jego", "jej", "swoje", "sobie",
    "wobec", "miedzy", "przed", "ponad", "tylko", "takze", "wiec", "czym",
    "jakie", "dlaczego", "historia", "wprowadzenie", "podstawy", "tom",
}


def tokenize(text: str) -> list[str]:
    words = re.findall(r"[a-ząćęłńóśźż]{4,}", text.lower())
    return [w for w in words if w not in STOP_WORDS]


def build_tags(title: str, author: str, school: str, year: int | None) -> list[str]:
    tags: set[str] = set(tokenize(title))
    if author:
        tags.add("autor:" + author.lower().strip())
    if school:
        tags.add("szkola:" + school.lower().strip())
    if year:
        tags.add(f"dekada:{(year // 10) * 10}s")
    return sorted(tags)


def main() -> None:
    source_db = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_DB
    con = sqlite3.connect(source_db)
    rows = con.execute(
        """
        SELECT
            e.id,
            e.polish_title,
            COALESCE(ec.name, ''),
            COALESCE(s.name_pl, ''),
            e.publication_year,
            COALESCE(e.publisher, ''),
            COALESCE(e.cover_image_path, ''),
            e.shelf_status
        FROM editions e
        LEFT JOIN economists ec ON e.economist_id = ec.id
        LEFT JOIN schools s ON ec.school_code = s.code
        WHERE e.item_type = 'book'
        ORDER BY e.id
        """
    ).fetchall()
    con.close()

    corpus = [
        f"{title} {title} {author} {school} {publisher}"
        for (_, title, author, school, _, publisher, _, _) in rows
    ]

    tfidf = TfidfVectorizer(ngram_range=(1, 2), min_df=1, max_features=800)
    svd = TruncatedSVD(n_components=16, random_state=42)
    vectors = Normalizer(norm="l2").fit_transform(svd.fit_transform(tfidf.fit_transform(corpus)))

    books = []
    for row, vec in zip(rows, vectors):
        book_id, title, author, school, year, publisher, cover_path, status = row
        cover_file = Path(cover_path).name if cover_path else ""
        books.append(
            {
                "id": book_id,
                "title": title.strip(),
                "author": author.strip(),
                "school": school.strip(),
                "year": year,
                "publisher": publisher.strip(),
                "coverFile": cover_file,
                "status": "READ" if status == "read" else "UNREAD",
                "tags": build_tags(title, author, school, year),
                "vector": [round(float(v), 4) for v in vec],
            }
        )

    OUTPUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_JSON.write_text(json.dumps(books, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Zapisano {len(books)} książek do {OUTPUT_JSON}")


if __name__ == "__main__":
    main()
