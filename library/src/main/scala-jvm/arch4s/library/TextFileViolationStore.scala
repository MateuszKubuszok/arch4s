package arch4s.library

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*

/** A [[ViolationStore]] backed by a text file with one violation key per line
  * (ArchUnit's `TextFileBasedViolationStore`). JVM only, because it uses `java.nio.file`.
  */
final class TextFileViolationStore(path: Path) extends ViolationStore:
  def load(): Set[String] =
    if Files.exists(path) then Files.readAllLines(path).asScala.map(_.trim).filter(_.nonEmpty).toSet
    else Set.empty

  def save(keys: Set[String]): Unit =
    val parent = path.getParent
    if parent != null then Files.createDirectories(parent)
    Files.write(path, keys.toList.sorted.mkString("\n").getBytes("UTF-8"))
end TextFileViolationStore
