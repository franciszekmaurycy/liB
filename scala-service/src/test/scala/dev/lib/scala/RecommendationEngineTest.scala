package dev.lib.scala

import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.junit.jupiter.api.Test

class RecommendationEngineTest:

  private val mises = Book(1L, "Ludzkie działanie", "Ludwig von Mises", "Austriacka", Some(2007),
    "Instytut Misesa", "c1.jpg", "READ", Set("ekonomia", "austriacka"), Vector(1.0, 0.0))
  private val hayek = Book(2L, "Pieniądz i kryzysy", "Friedrich Hayek", "Austriacka", Some(2014),
    "Instytut Misesa", "c2.jpg", "READING", Set("ekonomia", "austriacka"), Vector(0.95, 0.05))
  private val rothbard = Book(3L, "Wielki kryzys", "Murray Rothbard", "Austriacka", Some(2010),
    "Instytut Misesa", "c3.jpg", "UNREAD", Set("ekonomia", "austriacka", "kryzys"), Vector(0.9, 0.1))
  private val fiction = Book(4L, "Diuna", "Frank Herbert", "", Some(2021),
    "Rebis", "c4.jpg", "UNREAD", Set("scifi"), Vector(0.0, 1.0))

  private val engine = RecommendationEngine(List(mises, hayek, rothbard, fiction))

  @Test
  def similarReturnsClosestBookFirst(): Unit =
    val result = engine.similar(1L, "cosine", 2).get
    assertEquals(2L, result.head.book.id)
    assertTrue(result.head.score > result.last.score)

  @Test
  def similarReturnsNoneForMissingBook(): Unit =
    assertTrue(engine.similar(999L, "cosine", 5).isEmpty)

  @Test
  def nextReadsReturnsOnlyUnreadBooksForBothModels(): Unit =
    for model <- List("cosine", "jaccard") do
      val result = engine.nextReads(model, 5)
      assertEquals(3L, result.head.book.id)
      assertTrue(result.forall(_.book.status == "UNREAD"))
