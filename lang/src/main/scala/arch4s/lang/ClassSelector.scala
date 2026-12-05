package arch4s.lang

import arch4s.core.{ClassFlag, PackagePattern, ScalaClass}

/** A described predicate over the imported model: `predicate` is a plain `ScalaClass => Boolean` function;
  * `description` is used in rule descriptions and violation messages.
  */
object ClassSelector:
  val all: ClassSelector = ClassSelector(_ => true, "classes")

final case class ClassSelector(predicate: ScalaClass => Boolean, description: String):
  infix def inPackage(pattern: String): ClassSelector =
    ClassSelector(
      c => predicate(c) && PackagePattern.matches(pattern, c.packageName),
      s"$description in package '$pattern'"
    )

  def that(p: ScalaClass => Boolean, predicateDescription: String): ClassSelector =
    ClassSelector(c => predicate(c) && p(c), s"$description that $predicateDescription")

  def and(other: ClassSelector): ClassSelector =
    ClassSelector(c => predicate(c) && other.predicate(c), s"$description and ${other.description}")

  def or(other: ClassSelector): ClassSelector =
    ClassSelector(c => predicate(c) || other.predicate(c), s"$description or ${other.description}")

  def annotatedWith(annotationFullName: String): ClassSelector =
    that(c => c.annotations.exists(_.fullName == annotationFullName), s"annotated with $annotationFullName")

  def haveNameMatching(regex: String): ClassSelector =
    that(c => regex.r.findFirstIn(c.name).isDefined, s"have name matching '$regex'")

  def withFlag(flag: ClassFlag): ClassSelector =
    that(_.flags(flag), s"have modifier $flag")

  def matchesClass(c: ScalaClass): Boolean = predicate(c)
end ClassSelector
