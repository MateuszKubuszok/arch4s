package arch4s.lang

import arch4s.core.{ClassFlag, ClassName, Package, PackagePattern, ScalaClass}

import scala.annotation.targetName
import scala.reflect.ClassTag

/** A described predicate over the imported model: `predicate` is a plain `ScalaClass => Boolean` function;
  * `description` is used in rule descriptions and violation messages.
  */
object ClassSelector:
  val all: ClassSelector = ClassSelector(_ => true, "classes")

  /** Selector for a single class via `ClassTag` - the Scala replacement for Java's `Foo.class`:
    * `aClass[com.example.Foo]`.
    */
  def aClass[T](using ct: ClassTag[T]): ClassSelector =
    val name = ClassName.fromClassTag[T].value
    ClassSelector(_.ref.fullName == name, s"class '$name'")

final case class ClassSelector(predicate: ScalaClass => Boolean, description: String):
  infix def inPackage(pattern: String): ClassSelector =
    ClassSelector(
      c => predicate(c) && PackagePattern.matches(pattern, c.packageName),
      s"$description in package '$pattern'"
    )

  /** `classes in pkg"com.myapp..web"` - the `pkg"..."` interpolator (arch4s-macros) validates the literal at compile
    * time. Overloads share erasure (all opaque types are Strings), so they are disambiguated with `@targetName`.
    */
  @targetName("inPkg")
  infix def in(p: Package): ClassSelector = inPackage(p.value)

  /** `classes in className"com.myapp.Foo"` - exact class by name. */
  @targetName("inClassName")
  infix def in(c: ClassName): ClassSelector =
    ClassSelector(c2 => predicate(c2) && c2.ref.fullName == c.value, s"$description in class '${c.value}'")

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
