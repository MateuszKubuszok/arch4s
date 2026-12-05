package arch4s.lang

import arch4s.core.{ClassFlag, Package, PackagePattern, ScalaClass, TypeName}

import scala.annotation.targetName

/** A described predicate over the imported model: `predicate` is a plain `ScalaClass => Boolean` function;
  * `description` is used in rule descriptions and violation messages.
  */
object ClassSelector:
  val all: ClassSelector = ClassSelector(_ => true, "classes")

  /** A `theClass[T]` root is also a selector for that class: `access(theClass[com.x.Foo])`. (Lives in this companion so
    * it is found through the implicit scope of `ClassSelector`.)
    */
  given Conversion[ClassesRoot, ClassSelector] =
    _.selectedClass match
      case Some(t) => ClassSelector.all.in(t)
      case None    => ClassSelector.all

final case class ClassSelector(predicate: ScalaClass => Boolean, description: String):
  /** `classes in pkg"com.myapp..web"` - the `pkg"..."` interpolator (arch4s-macros) validates the literal at compile
    * time; `Package("...")` validates at runtime. Overloads share erasure (all opaque types are Strings), so they are
    * disambiguated with `@targetName`.
    */
  @targetName("inPkg")
  infix def in(p: Package): ClassSelector =
    ClassSelector(
      c => predicate(c) && PackagePattern.matches(p, c.packageName),
      s"$description in package '${p.value}'"
    )

  /** `classes in className"com.myapp.Foo"` - exact class by name. */
  @targetName("inTypeName")
  infix def in(t: TypeName): ClassSelector =
    ClassSelector(c2 => predicate(c2) && c2.ref.fullName == t.value, s"$description in type '${t.value}'")

  def that(p: ScalaClass => Boolean, predicateDescription: String): ClassSelector =
    ClassSelector(c => predicate(c) && p(c), s"$description that $predicateDescription")

  def and(other: ClassSelector): ClassSelector =
    ClassSelector(c => predicate(c) && other.predicate(c), s"$description and ${other.description}")

  def or(other: ClassSelector): ClassSelector =
    ClassSelector(c => predicate(c) || other.predicate(c), s"$description or ${other.description}")

  def annotatedWith(annotation: TypeName): ClassSelector =
    that(c => c.annotations.exists(a => annotation.matchesFullName(a.fullName)), s"annotated with ${annotation.value}")

  def haveNameMatching(regex: String): ClassSelector =
    that(c => regex.r.findFirstIn(c.name).isDefined, s"have name matching '$regex'")

  def withFlag(flag: ClassFlag): ClassSelector =
    that(_.flags(flag), s"have modifier $flag")

  def matchesClass(c: ScalaClass): Boolean = predicate(c)
end ClassSelector
