package dev.lib.scala

import com.fasterxml.jackson.core.`type`.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.scala.DefaultScalaModule
import com.sun.net.httpserver.{HttpExchange, HttpServer}

import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.nio.file.Path

object ScalaLibraryApp:

  private val mapper = ObjectMapper().registerModule(DefaultScalaModule)

  def main(args: Array[String]): Unit =
    val catalogPath = sys.env.getOrElse("LIB_CATALOG_PATH", "../data/catalog.json")
    val port = sys.env.getOrElse("PORT", "8081").toInt
    val books = loadBooks(Path.of(catalogPath))
    val engine = RecommendationEngine(books)

    val server = HttpServer.create(InetSocketAddress(port), 0)
    server.createContext("/health", ex => sendJson(ex, 200, Map("status" -> "UP", "books" -> books.size)))
    server.createContext("/api/books", ex => handleBooks(ex, engine))
    server.createContext("/api/recommendations/next", ex => handleNext(ex, engine))
    server.start()
    println(s"liB (Scala 3) nasłuchuje na http://localhost:$port (${books.size} książek)")

  private def handleBooks(ex: HttpExchange, engine: RecommendationEngine): Unit =
    val segments = ex.getRequestURI.getPath.stripPrefix("/").split("/").toList
    val params = parseQuery(ex.getRequestURI.getRawQuery)
    val model = params.getOrElse("model", "cosine")
    val limit = params.get("limit").flatMap(_.toIntOption).getOrElse(5)

    segments match
      case List("api", "books") =>
        sendJson(ex, 200, engine.books)
      case List("api", "books", idRaw, "similar") =>
        idRaw.toLongOption.flatMap(id => engine.similar(id, model, limit)) match
          case Some(recs) => sendJson(ex, 200, recs)
          case None       => sendJson(ex, 404, Map("error" -> s"Nie znaleziono książki: $idRaw"))
      case _ =>
        sendJson(ex, 404, Map("error" -> "Nie znaleziono ścieżki"))

  private def handleNext(ex: HttpExchange, engine: RecommendationEngine): Unit =
    val params = parseQuery(ex.getRequestURI.getRawQuery)
    val model = params.getOrElse("model", "cosine")
    val limit = params.get("limit").flatMap(_.toIntOption).getOrElse(5)
    try sendJson(ex, 200, engine.nextReads(model, limit))
    catch case e: IllegalArgumentException => sendJson(ex, 400, Map("error" -> e.getMessage))

  private def loadBooks(path: Path): List[Book] =
    mapper.readValue(path.toFile, new TypeReference[List[Book]] {})

  private def parseQuery(raw: String): Map[String, String] =
    Option(raw).toList
      .flatMap(_.split("&"))
      .map(_.split("=", 2))
      .collect { case Array(k, v) => k -> v }
      .toMap

  private def sendJson(ex: HttpExchange, status: Int, payload: Any): Unit =
    val bytes = mapper.writeValueAsBytes(payload)
    ex.getResponseHeaders.set("Content-Type", "application/json; charset=utf-8")
    ex.sendResponseHeaders(status, bytes.length)
    val out = ex.getResponseBody
    out.write(bytes)
    out.close()
