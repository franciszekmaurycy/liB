package dev.lib.scala

class RecommendationEngine(val books: List[Book]):

  private val byId: Map[Long, Book] = books.map(b => b.id -> b).toMap

  def similar(bookId: Long, model: String, limit: Int): Option[List[Recommendation]] =
    byId.get(bookId).map { target =>
      books
        .filter(_.id != target.id)
        .map(candidate => Recommendation(candidate, scorePair(target, candidate, model), model))
        .sortBy(-_.score)
        .take(limit)
    }

  def nextReads(model: String, limit: Int): List[Recommendation] =
    val (engaged, unread) = books.partition(_.status != "UNREAD")
    if engaged.isEmpty then Nil
    else
      val scored = model match
        case "cosine" =>
          val profile = averageVector(engaged)
          unread.map(b => Recommendation(b, cosine(profile, b.vector), model))
        case "jaccard" =>
          val profileTags = engaged.flatMap(_.tags).toSet
          unread.map(b => Recommendation(b, jaccard(profileTags, b.tags), model))
        case other =>
          throw IllegalArgumentException(s"Nieznany model: $other")
      scored.sortBy(-_.score).take(limit)

  private def scorePair(a: Book, b: Book, model: String): Double =
    model match
      case "cosine"  => cosine(a.vector, b.vector)
      case "jaccard" => jaccard(a.tags, b.tags)
      case other     => throw IllegalArgumentException(s"Nieznany model: $other")

  private def averageVector(items: List[Book]): Vector[Double] =
    val dims = items.head.vector.size
    (0 until dims).map(i => items.map(_.vector(i)).sum / items.size).toVector

  private def cosine(u: Vector[Double], v: Vector[Double]): Double =
    val dot = u.zip(v).map((a, b) => a * b).sum
    val denom = math.sqrt(u.map(x => x * x).sum) * math.sqrt(v.map(x => x * x).sum)
    if denom == 0.0 then 0.0 else dot / denom

  private def jaccard(a: Set[String], b: Set[String]): Double =
    val unionSize = (a union b).size
    if unionSize == 0 then 0.0 else (a intersect b).size.toDouble / unionSize
