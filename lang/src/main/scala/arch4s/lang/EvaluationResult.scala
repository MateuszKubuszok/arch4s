package arch4s.lang

import arch4s.core.SourcePos

/** A single rule violation, with an optional source position. */
final case class Violation(description: String, pos: Option[SourcePos] = None):
  def message: String = pos.fold(description)(p => s"$description (${p.describe})")
end Violation

/** The outcome of evaluating an [[ArchRule]] against imported classes. */
final case class EvaluationResult(ruleDescription: String, violations: List[Violation] = Nil):
  def hasViolation: Boolean = violations.nonEmpty

  def report: String =
    val header = s"Architecture rule violated: $ruleDescription"
    val lines = violations.map(v => s"  - ${v.message}")
    (header +: lines).mkString("\n")
end EvaluationResult
