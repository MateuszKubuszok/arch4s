package arch4s.lang

import arch4s.core.ScalaClasses

/** Thrown by [[ArchRule.check]] when a rule is violated. Carries a formatted report. */
final class Arch4sAssertionError(message: String) extends AssertionError(message)

/** A composable architecture rule: a description plus a plain function `ScalaClasses => EvaluationResult`. Because
  * `evaluate` is just a function, rules compose with the standard `andThen`/`compose`, and the extension methods in the
  * companion add `rule(classes)`, `check`, `and`, `or`, `as`.
  */
final case class ArchRule(description: String, evaluate: ScalaClasses => EvaluationResult)

object ArchRule:
  extension (rule: ArchRule)
    def apply(classes: ScalaClasses): EvaluationResult = rule.evaluate(classes)

    /** Evaluates the rule and throws [[Arch4sAssertionError]] listing all violations if any. */
    def check(classes: ScalaClasses): Unit =
      val result = rule.evaluate(classes)
      if result.hasViolation then throw Arch4sAssertionError(result.report)

    def and(other: ArchRule): ArchRule =
      ArchRule(
        s"(${rule.description}) and (${other.description})",
        classes =>
          val a = rule.evaluate(classes)
          val b = other.evaluate(classes)
          EvaluationResult(s"${a.ruleDescription} and ${b.ruleDescription}", a.violations ++ b.violations)
      )

    def or(other: ArchRule): ArchRule =
      ArchRule(
        s"(${rule.description}) or (${other.description})",
        classes =>
          val a = rule.evaluate(classes)
          val b = other.evaluate(classes)
          if !a.hasViolation || !b.hasViolation then EvaluationResult(rule.description)
          else EvaluationResult(rule.description, a.violations ++ b.violations)
      )

    def as(newDescription: String): ArchRule = rule.copy(description = newDescription)
end ArchRule
