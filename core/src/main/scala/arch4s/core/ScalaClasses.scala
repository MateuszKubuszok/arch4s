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

  def filter(p: ScalaClass => Boolean): ScalaClasses = ScalaClasses(classes.filter(p))

  /** Classes that have at least one dependency targeting `c` (the reverse of `c.dependencies`). */
  def dependentsOf(c: ScalaClass): List[ScalaClass] =
    classes.filter(o => o.ref != c.ref && o.dependencies.exists(_.target == c.ref))

  /** All classes reachable from `c` through dependency edges inside this model (excluding `c` itself). */
  def transitiveDependenciesOf(c: ScalaClass): Set[ScalaClass] =
    val seen = scala.collection.mutable.Set[ScalaClass]()
    val queue = scala.collection.mutable.Queue[ScalaClass]()
    byFullName(c.ref.fullName).foreach(queue.enqueue(_))
    while queue.nonEmpty do
      val cur = queue.dequeue()
      cur.dependencies.flatMap(d => byFullName(d.target.fullName)).filterNot(seen.contains).foreach { t =>
        seen += t
        queue.enqueue(t)
      }
    seen.toSet

  def ++(other: ScalaClasses): ScalaClasses =
    ScalaClasses((classes ++ other.classes).distinctBy(_.ref.fullName))
end ScalaClasses
