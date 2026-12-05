package arch4s.core

/** The imported code model: a set of classes plus package-level selectors. */
final case class ScalaClasses(classes: List[ScalaClass]):
  def all: List[ScalaClass] = classes
  def isEmpty: Boolean = classes.isEmpty

  def inPackage(pattern: String): ScalaClasses =
    ScalaClasses(classes.filter(c => PackagePattern.matches(pattern, c.packageName)))

  def byFullName(fullName: String): Option[ScalaClass] =
    classes.find(_.ref.fullName == fullName)

  def dependencies: List[Dependency] = classes.flatMap(_.dependencies)

  def packages: List[String] = classes.map(_.packageName).distinct.sorted

  def ++(other: ScalaClasses): ScalaClasses =
    ScalaClasses((classes ++ other.classes).distinctBy(_.ref.fullName))
end ScalaClasses
