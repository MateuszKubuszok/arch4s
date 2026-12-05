package arch4s.lang

import arch4s.core.SourcePos

/** A single rule violation, with an optional source position and a priority. */
final case class Violation(description: String, pos: Option[SourcePos] = None, priority: Priority = Priority.MEDIUM):
  def message: String = pos.fold(description)(p => s"$description (${p.describe})")

  /** Stable identity used by the freezing violation store (position-independent). */
  def key: String = description
end Violation

/** The outcome of evaluating an [[ArchRule]] against imported classes.
  *
  * @param considered
  *   how many classes the rule actually applied to (0 means the rule matched nothing, which fails `check` unless the
  *   rule allows empty should)
  */
final case class EvaluationResult(ruleDescription: String, violations: List[Violation] = Nil, considered: Int = 0):
  def hasViolation: Boolean = violations.nonEmpty

  def report: String =
    val header = s"Architecture rule violated: $ruleDescription"
    val sorted = violations.sortBy(v => -v.priority.rank)
    val lines = sorted.map(v => s"  - ${v.message}")
    (header +: lines).mkString("\n")
end EvaluationResult
