package arch4s.lang

import arch4s.core.{ScalaClass, ScalaClasses}

/** Programmatic rule construction: builds an [[ArchRule]] from a list of [[SegmentSpec]]s. The fluent DSL in
  * `arch4s.lang.Dsl` is sugar over this.
  */
object Rules:

  def segments(description: String, specs: List[SegmentSpec]): ArchRule =
    val fullDescription =
      if specs.isEmpty then description
      else
        val segLines = specs.flatMap { s =>
          val head = s"  ${s.description}:"
          val lines =
            s.prohibitions.map(p => s"    not access ${p.description}") ++
              s.permissions.map(p => s"    access ${p.description}")
          if lines.isEmpty then List(head) else head +: lines
        }
        (description +: segLines).mkString("\n")
    ArchRule(fullDescription, model => evaluate(specs, model, fullDescription))

  private def evaluate(specs: List[SegmentSpec], model: ScalaClasses, description: String): EvaluationResult =
    val violations = specs.flatMap { seg =>
      model.classes.filter(c => seg.matchesPackage(c.packageName)).flatMap { cls =>
        cls.dependencies.flatMap { dep =>
          val origin = dep.originMember.fold(cls.name)(m => s"${cls.name}.$m")
          // Prohibitions match any target (even outside the imported model, e.g. an
          // external library), via a synthetic view of the target reference.
          val targetView = model
            .byFullName(dep.target.fullName)
            .orElse(Some(ScalaClass(dep.target, dep.target.packageName, Set.empty, Nil, Nil, Nil, Nil)))
          if seg.prohibitions.exists(p => targetView.exists(t => p.matchesClass(t))) then
            List(
              (
                s"$origin|${dep.target.fullName}|forbidden",
                Violation(
                  s"$origin ${dep.kind.describe} ${dep.target.fullName}, which is forbidden (${seg.description})",
                  dep.pos
                )
              )
            )
          // May-only checks only dependencies to classes inside the imported model,
          // so external libraries (scala.*, java.*) do not produce noise.
          else if seg.mayOnly
            && model.byFullName(dep.target.fullName).isDefined
            && !seg.matchesPackage(dep.target.packageName)
            && !seg.permissions.exists(p => targetView.exists(t => p.matchesClass(t)))
          then
            List(
              (
                s"$origin|${dep.target.fullName}|mayOnly",
                Violation(
                  s"$origin ${dep.kind.describe} ${dep.target.fullName}, but ${seg.description} may only access ${seg.permissions.map(_.description).mkString(", ")}",
                  dep.pos
                )
              )
            )
          else Nil
        }
      }
    }
    EvaluationResult(description, violations.distinctBy(_._1).map(_._2))
end Rules
