package arch4s.library

import arch4s.core.{Package, PackagePattern, ScalaClasses}
import arch4s.lang.{ArchRule, EvaluationResult, Violation}

/** Slice-based rules, the equivalent of ArchUnit's `SlicesRuleDefinition`. */
object Slices:

  /** No cyclic dependencies between packages matching `pattern` (default: all packages). Violations report one concrete
    * cycle per cyclic group, e.g. `a -> b -> c -> a`.
    */
  def noPackageCycles(pattern: Package = Package("..")): ArchRule =
    val description = s"packages matching '${pattern.value}' should not form dependency cycles"
    ArchRule(
      description,
      model =>
        val pkgs = model.packages.filter(p => PackagePattern.matches(pattern, p))
        val edges = model.classes
          .filter(c => pkgs.contains(c.packageName))
          .flatMap(c => c.dependencies.map(d => (c.packageName, d.target.packageName)))
          .filter { case (a, b) => a != b && pkgs.contains(b) }
          .distinct
        val graph: Map[String, Set[String]] =
          edges.groupBy(_._1).map((k, v) => k -> v.map(_._2).toSet)
        val cycles = CycleFinder.findCycles(graph)
        EvaluationResult(
          description,
          cycles.map(c => Violation(s"package dependency cycle: ${c.mkString(" -> ")}")),
          model.classes.size
        )
    )

  /** No cyclic dependencies between classes (optionally restricted to classes in packages matching `packagePattern`).
    * Violations report one concrete cycle per cyclic group.
    */
  def noClassCycles(packagePattern: Option[Package] = None): ArchRule =
    val description = packagePattern match
      case Some(p) => s"classes in packages matching '${p.value}' should not form dependency cycles"
      case None    => "classes should not form dependency cycles"
    ArchRule(
      description,
      model =>
        val classes = packagePattern match
          case Some(p) => model.classes.filter(c => PackagePattern.matches(p, c.packageName))
          case None    => model.classes
        val names = classes.map(_.ref.fullName).toSet
        val edges = classes
          .flatMap(c => c.dependencies.map(d => (c.ref.fullName, d.target.fullName)))
          .filter { case (a, b) => a != b && names.contains(b) }
          .distinct
        val graph: Map[String, Set[String]] =
          edges.groupBy(_._1).map((k, v) => k -> v.map(_._2).toSet)
        val cycles = CycleFinder.findCycles(graph)
        EvaluationResult(
          description,
          cycles.map(c => Violation(s"class dependency cycle: ${c.mkString(" -> ")}")),
          classes.size
        )
    )
end Slices
