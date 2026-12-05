package arch4s.lang

import arch4s.core.{PackagePattern, ScalaClass}

/** A described predicate over the imported model: `predicate` is a plain
  * `ScalaClass => Boolean` (combinators use the built-in `Function1.and`/`or`),
  * `description` is used in rule descriptions and violation messages.
  */
final case class ClassSelector(predicate: ScalaClass => Boolean, description: String):
  infix def inPackage(pattern: String): ClassSelector =
    ClassSelector(
      c => predicate(c) && PackagePattern.matches(pattern, c.packageName),
      s"$description in package '$pattern'")

  def that(p: ScalaClass => Boolean, predicateDescription: String): ClassSelector =
    ClassSelector(predicate.and(p), s"$description that $predicateDescription")

  def and(other: ClassSelector): ClassSelector =
    ClassSelector(predicate.and(other.predicate), s"$description and ${other.description}")

  def or(other: ClassSelector): ClassSelector =
    ClassSelector(predicate.or(other.predicate), s"$description or ${other.description}")

  def matchesClass(c: ScalaClass): Boolean = predicate(c)
end ClassSelector
