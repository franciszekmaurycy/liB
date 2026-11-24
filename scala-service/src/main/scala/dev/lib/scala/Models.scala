package dev.lib.scala

final case class Book(
    id: Long,
    title: String,
    author: String,
    school: String,
    year: Option[Int],
    publisher: String,
    coverFile: String,
    status: String,
    tags: Set[String],
    vector: Vector[Double]
)

final case class Recommendation(book: Book, score: Double, model: String)
